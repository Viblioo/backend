package com.revibe.backend.application.service.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.account.AccountDeletionPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.service.album.StoredFileRemover;
import com.revibe.backend.application.service.auth.TwoFactorCodeChecker;
import com.revibe.backend.application.service.user.MyProfiles;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import com.revibe.backend.support.TestUsers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeleteAccountServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");

    @Mock
    private MyProfiles myProfiles;
    @Mock
    private PasswordConfirmation passwordConfirmation;
    @Mock
    private TwoFactorRepositoryPort twoFactors;
    @Mock
    private TwoFactorCodeChecker codeChecker;
    @Mock
    private RateLimiterPort rateLimiter;
    @Mock
    private AccountDeletionPort accountDeletion;
    @Mock
    private GraphOutboxPort outbox;
    @Mock
    private StoredFileRemover fileRemover;
    @Mock
    private SessionPort sessions;

    private DeleteAccountService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new DeleteAccountService(myProfiles, passwordConfirmation, twoFactors, codeChecker, rateLimiter,
                accountDeletion, outbox, fileRemover, sessions, Clock.fixed(NOW, ZoneOffset.UTC));
        user = TestUsers.user(UserStatus.ACTIVE);
        when(myProfiles.requireForUpdate(user.getId())).thenReturn(user);
    }

    @Test
    void withoutTwoFactorAnonymizesSyncsTheGraphAndCleansUp() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(accountDeletion.anonymize(user.getId(), NOW)).thenReturn(List.of("avatars/a.jpg", "photos/b.jpg"));

        service.delete(user.getId(), "secreta", null);

        var event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        assertThat(event.getValue().getEventType()).isEqualTo(OutboxEventType.USER_DELETED);
        assertThat(event.getValue().getPayload()).contains(user.getId().toString());
        // Sin transacción el "después del commit" va al momento: por eso las sesiones se cierran dos veces seguidas
        verify(fileRemover).removeNow("avatars/a.jpg");
        verify(fileRemover).removeNow("photos/b.jpg");
        verify(sessions, times(2)).revokeAll(user.getId());
    }

    @Test
    void ifTheSessionsCannotBeClosedTheDeletionFails() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(accountDeletion.anonymize(user.getId(), NOW)).thenReturn(List.of("avatars/a.jpg"));
        doThrow(new IllegalStateException("Redis caído")).when(sessions).revokeAll(user.getId());

        // La excepción deshace la transacción, y los ficheros siguen en su sitio
        assertThatThrownBy(() -> service.delete(user.getId(), "secreta", null))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(fileRemover);
    }

    @Test
    void wrongPasswordDeletesNothing() {
        doThrow(new InvalidUserDataException("password", "La contraseña no es correcta")).when(passwordConfirmation)
                .check(user, "mala");

        assertThatThrownBy(() -> service.delete(user.getId(), "mala", null))
                .isInstanceOf(InvalidUserDataException.class);

        verifyNoInteractions(accountDeletion, outbox, sessions);
    }

    @Test
    void withTwoFactorTheCodeIsRequired() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(enabled()));

        assertThatThrownBy(() -> service.delete(user.getId(), "secreta", null))
                .isInstanceOf(InvalidUserDataException.class);

        verify(rateLimiter).recordFailure(RateLimit.TWO_FACTOR_FAILURES_PER_USER, user.getId().toString());
        verify(accountDeletion, never()).anonymize(any(), any());
    }

    @Test
    void withTwoFactorAValidCodeOrBackupCodeDeletes() {
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(enabled()));
        when(codeChecker.matchesCodeOrBackup(eq(user.getId()), eq("SECRET"), eq("abcde-fghjk"))).thenReturn(true);
        when(accountDeletion.anonymize(user.getId(), NOW)).thenReturn(List.of());

        service.delete(user.getId(), "secreta", " abcde-fghjk ");

        verify(rateLimiter).reset(RateLimit.TWO_FACTOR_FAILURES_PER_USER, user.getId().toString());
        verify(accountDeletion).anonymize(user.getId(), NOW);
        verify(sessions, times(2)).revokeAll(user.getId());
    }

    private TwoFactor enabled() {
        return new TwoFactor(user.getId(), "SECRET", NOW.minusSeconds(60));
    }
}
