package com.revibe.backend.application.service;

import static com.revibe.backend.application.ports.output.security.RateLimit.TWO_FACTOR_FAILURES_PER_USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.TotpPort;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.auth.BackupCodes;
import com.revibe.backend.application.service.auth.TwoFactorCodeChecker;
import com.revibe.backend.application.service.auth.TwoFactorService;
import com.revibe.backend.domain.exception.InvalidTwoFactorStateException;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.domain.model.UserStatus;
import com.revibe.backend.support.TestUsers;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TwoFactorServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");
    private static final String SECRET = "JBSWY3DPEHPK3PXP";

    @Mock
    private UserRepositoryPort users;
    @Mock
    private TwoFactorRepositoryPort twoFactors;
    @Mock
    private TotpPort totp;
    @Mock
    private TwoFactorCodeChecker codeChecker;
    @Mock
    private RateLimiterPort limiter;
    @Mock
    private BackupCodes backupCodes;
    @Mock
    private PasswordHasherPort passwordHasher;

    private TwoFactorService service;
    private final com.revibe.backend.domain.model.User user = TestUsers.user(UserStatus.ACTIVE);

    @BeforeEach
    void setUp() {
        service = new TwoFactorService(users, twoFactors, totp, codeChecker, backupCodes, passwordHasher, limiter,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void setupStoresANewSecretWithoutEnablingIt() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(totp.generateSecret()).thenReturn(SECRET);
        when(totp.otpauthUri(SECRET, user.getEmail())).thenReturn("otpauth://...");

        var setup = service.startSetup(user.getId());

        assertThat(setup.secret()).isEqualTo(SECRET);
        assertThat(setup.otpauthUri()).isEqualTo("otpauth://...");
        verify(twoFactors).save(new TwoFactor(user.getId(), SECRET, null));
    }

    @Test
    void setupIsRejectedWhenAlreadyEnabled() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, NOW)));

        assertThatThrownBy(() -> service.startSetup(user.getId())).isInstanceOf(InvalidTwoFactorStateException.class);
        verify(twoFactors, never()).save(any());
    }

    @Test
    void correctCodeEnablesItNow() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, null)));
        when(codeChecker.matches(user.getId(), SECRET, "123456")).thenReturn(true);

        when(backupCodes.regenerate(user.getId())).thenReturn(List.of("abcde-fghjk"));

        assertThat(service.enable(user.getId(), "123456")).containsExactly("abcde-fghjk");

        verify(twoFactors).save(new TwoFactor(user.getId(), SECRET, NOW));
        verify(limiter).reset(TWO_FACTOR_FAILURES_PER_USER, user.getId().toString());
    }

    @Test
    void wrongCodeIs400AndCounted() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, null)));
        when(codeChecker.matches(user.getId(), SECRET, "000000")).thenReturn(false);

        assertThatThrownBy(() -> service.enable(user.getId(), "000000"))
                .isInstanceOf(InvalidUserDataException.class);
        verify(limiter).recordFailure(TWO_FACTOR_FAILURES_PER_USER, user.getId().toString());
        verify(twoFactors, never()).save(any());
    }

    @Test
    void enableWithoutSetupOrWhenAlreadyEnabledIsAConflict() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.enable(user.getId(), "123456"))
                .isInstanceOf(InvalidTwoFactorStateException.class);

        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, NOW)));
        assertThatThrownBy(() -> service.enable(user.getId(), "123456"))
                .isInstanceOf(InvalidTwoFactorStateException.class);

        verifyNoInteractions(codeChecker);
    }

    @Test
    void blockedUserCannotTryCodes() {
        when(limiter.blockedFor(TWO_FACTOR_FAILURES_PER_USER, user.getId().toString()))
                .thenReturn(Optional.of(Duration.ofMinutes(3)));

        assertThatThrownBy(() -> service.enable(user.getId(), "123456")).isInstanceOf(TooManyRequestsException.class);
        verifyNoInteractions(codeChecker);
    }

    @Test
    void disableNeedsPasswordAndCodeOrBackupCode() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, NOW)));
        when(passwordHasher.matches("bien", user.getPasswordHash())).thenReturn(true);
        when(codeChecker.matchesCodeOrBackup(user.getId(), SECRET, "abcde-fghjk")).thenReturn(true);

        service.disable(user.getId(), "bien", "abcde-fghjk");

        verify(twoFactors).delete(user.getId());
        verify(backupCodes).deleteAll(user.getId());
    }

    @Test
    void disableWithWrongPasswordChangesNothing() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, NOW)));
        when(passwordHasher.matches("mal", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> service.disable(user.getId(), "mal", "123456"))
                .isInstanceOf(InvalidUserDataException.class)
                .extracting("field")
                .isEqualTo("password");
        verify(twoFactors, never()).delete(any());
        verifyNoInteractions(codeChecker);
    }

    @Test
    void disableWhenNotEnabledIsAConflict() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, null)));

        assertThatThrownBy(() -> service.disable(user.getId(), "bien", "123456"))
                .isInstanceOf(InvalidTwoFactorStateException.class);
    }

    @Test
    void regenerateBackupCodesOnlyAcceptsAppCode() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, NOW)));
        when(codeChecker.matches(user.getId(), SECRET, "123456")).thenReturn(true);
        when(backupCodes.regenerate(user.getId())).thenReturn(List.of("a", "b"));

        assertThat(service.regenerateBackupCodes(user.getId(), "123456")).hasSize(2);
        verify(codeChecker, never()).matchesCodeOrBackup(any(), any(), any());
    }

    @Test
    void statusCountsRemainingBackupCodes() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, NOW)));
        when(backupCodes.remaining(user.getId())).thenReturn(7);

        var status = service.status(user.getId());
        assertThat(status.enabled()).isTrue();
        assertThat(status.backupCodesRemaining()).isEqualTo(7);
    }
}
