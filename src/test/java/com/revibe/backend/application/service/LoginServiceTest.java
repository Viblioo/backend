package com.revibe.backend.application.service;

import static com.revibe.backend.application.ports.output.security.RateLimit.LOGIN_FAILURES_PER_ACCOUNT;
import static com.revibe.backend.application.ports.output.security.RateLimit.LOGIN_FAILURES_PER_IP;
import static com.revibe.backend.application.ports.output.security.RateLimit.TWO_FACTOR_FAILURES_PER_USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.auth.LoginCommand;
import com.revibe.backend.application.ports.input.auth.LoginResult;
import com.revibe.backend.application.ports.input.auth.TwoFactorChallenge;
import com.revibe.backend.application.ports.input.auth.TwoFactorLoginCommand;
import com.revibe.backend.application.ports.output.security.LoginChallengePort;
import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.auth.LoginService;
import com.revibe.backend.application.service.auth.TwoFactorCodeChecker;
import com.revibe.backend.domain.exception.AccountNotActiveException;
import com.revibe.backend.domain.exception.InvalidCredentialsException;
import com.revibe.backend.domain.exception.InvalidTwoFactorCodeException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.domain.model.UserStatus;
import com.revibe.backend.support.TestUsers;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final String IP = "10.0.0.1";
    private static final String PASSWORD = "Secreta123!";
    private static final String DUMMY_HASH = "dummy-hash";
    private static final String SECRET = "JBSWY3DPEHPK3PXP";

    @Mock
    private UserRepositoryPort users;
    @Mock
    private PasswordHasherPort hasher;
    @Mock
    private SessionPort sessions;
    @Mock
    private RateLimiterPort limiter;
    @Mock
    private TwoFactorRepositoryPort twoFactors;
    @Mock
    private TwoFactorCodeChecker codeChecker;
    @Mock
    private LoginChallengePort challenges;

    private LoginService service;

    @BeforeEach
    void setUp() {
        when(hasher.hash(anyString())).thenReturn(DUMMY_HASH); // el hash señuelo del constructor
        service = new LoginService(users, hasher, sessions, limiter, twoFactors, codeChecker, challenges);
    }

    @Test
    void activeUserWithCorrectPasswordGetsASessionAndCounterIsReset() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches(PASSWORD, TestUsers.PASSWORD_HASH)).thenReturn(true);
        when(sessions.create(eq(user.getId()), any())).thenReturn("token-123");
        when(sessions.ttl()).thenReturn(Duration.ofDays(30));

        var result = (LoginResult) service.login(new LoginCommand("  Maria ", PASSWORD, IP));

        assertThat(result.token()).isEqualTo("token-123");
        assertThat(result.user()).isSameAs(user);
        assertThat(result.expiresIn()).isEqualTo(Duration.ofDays(30));
        verify(limiter).reset(LOGIN_FAILURES_PER_ACCOUNT, user.getId().toString());
        verify(limiter, never()).recordFailure(any(), any());
    }

    @Test
    void loginWithEmailLooksUpByEmail() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByEmail("maria@example.com")).thenReturn(Optional.of(user));
        when(hasher.matches(PASSWORD, TestUsers.PASSWORD_HASH)).thenReturn(true);
        when(sessions.create(eq(user.getId()), any())).thenReturn("token");
        when(sessions.ttl()).thenReturn(Duration.ofDays(30));

        var result = (LoginResult) service.login(new LoginCommand("Maria@Example.com", PASSWORD, IP));

        assertThat(result.user()).isSameAs(user);
        verify(users, never()).findByUsername(any());
    }

    @Test
    void wrongPasswordIsRejectedAndCountedForAccountAndIp() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches("mala", TestUsers.PASSWORD_HASH)).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", "mala", IP)))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(limiter).recordFailure(LOGIN_FAILURES_PER_ACCOUNT, user.getId().toString());
        verify(limiter).recordFailure(LOGIN_FAILURES_PER_IP, IP);
        verify(sessions, never()).create(any());
    }

    @Test
    void unknownUserComparesAgainstDummyHashAndIsCountedByWhatWasTyped() {
        when(users.findByUsername("nadie")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginCommand("nadie", PASSWORD, IP)))
                .isInstanceOf(InvalidCredentialsException.class);

        // Mismo trabajo (un BCrypt) que si existiera: no se distingue por tiempo
        verify(hasher).matches(PASSWORD, DUMMY_HASH);
        verify(limiter).recordFailure(LOGIN_FAILURES_PER_ACCOUNT, "nadie");
        verify(limiter).recordFailure(LOGIN_FAILURES_PER_IP, IP);
    }

    @Test
    void blockedAccountIsRejectedEvenWithCorrectPasswordAndPasswordIsNotChecked() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(limiter.blockedFor(LOGIN_FAILURES_PER_IP, IP)).thenReturn(Optional.empty());
        when(limiter.blockedFor(LOGIN_FAILURES_PER_ACCOUNT, user.getId().toString()))
                .thenReturn(Optional.of(Duration.ofMinutes(10)));

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", PASSWORD, IP)))
                .isInstanceOf(TooManyRequestsException.class)
                .extracting(e -> ((TooManyRequestsException) e).getRetryAfter())
                .isEqualTo(Duration.ofMinutes(10));

        verify(hasher, never()).matches(any(), any());
        verify(sessions, never()).create(any());
    }

    @Test
    void blockedIpIsRejectedBeforeLookingUpTheUser() {
        when(limiter.blockedFor(LOGIN_FAILURES_PER_IP, IP)).thenReturn(Optional.of(Duration.ofMinutes(5)));

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", PASSWORD, IP)))
                .isInstanceOf(TooManyRequestsException.class);

        verifyNoInteractions(users, sessions);
    }

    @Test
    void pendingUserWithCorrectPasswordGets403AndCounterIsReset() {
        var user = TestUsers.user(UserStatus.PENDING);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches(PASSWORD, TestUsers.PASSWORD_HASH)).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", PASSWORD, IP)))
                .isInstanceOf(AccountNotActiveException.class)
                .extracting(e -> ((AccountNotActiveException) e).getStatus())
                .isEqualTo(UserStatus.PENDING);

        verify(limiter).reset(LOGIN_FAILURES_PER_ACCOUNT, user.getId().toString());
        verify(sessions, never()).create(any());
    }

    @Test
    void suspendedUserWithCorrectPasswordGets403() {
        var user = TestUsers.user(UserStatus.SUSPENDED);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches(PASSWORD, TestUsers.PASSWORD_HASH)).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", PASSWORD, IP)))
                .isInstanceOf(AccountNotActiveException.class);
    }

    @Test
    void deletedUserBehavesAsIfItDidNotExist() {
        var user = TestUsers.user(UserStatus.DELETED);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches(PASSWORD, TestUsers.PASSWORD_HASH)).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", PASSWORD, IP)))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(sessions, never()).create(any());
    }

    @Test
    void passwordLongerThan72BytesNeverMatchesAndCountsAsFailure() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        String tooLong = "ñ".repeat(37); // 74 bytes en UTF-8

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", tooLong, IP)))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(hasher, never()).matches(any(), any());
        verify(limiter).recordFailure(LOGIN_FAILURES_PER_ACCOUNT, user.getId().toString());
    }

    // ---------------------------------------------------------------- 2FA

    @Test
    void userWithTwoFactorEnabledGetsAChallengeInsteadOfASession() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches(PASSWORD, TestUsers.PASSWORD_HASH)).thenReturn(true);
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(enabled(user.getId())));
        when(challenges.create(user.getId())).thenReturn("challenge-1");
        when(challenges.ttl()).thenReturn(Duration.ofMinutes(5));

        var outcome = service.login(new LoginCommand("maria", PASSWORD, IP));

        assertThat(outcome).isEqualTo(new TwoFactorChallenge("challenge-1", Duration.ofMinutes(5)));
        verify(sessions, never()).create(any());
    }

    @Test
    void twoFactorSetupNotConfirmedYetDoesNotAskForTheCode() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches(PASSWORD, TestUsers.PASSWORD_HASH)).thenReturn(true);
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(new TwoFactor(user.getId(), SECRET, null)));
        when(sessions.create(eq(user.getId()), any())).thenReturn("token");

        assertThat(service.login(new LoginCommand("maria", PASSWORD, IP))).isInstanceOf(LoginResult.class);
        verify(challenges, never()).create(any());
    }

    @Test
    void wrongPasswordNeverRevealsWhetherTwoFactorIsEnabled() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(users.findByUsername("maria")).thenReturn(Optional.of(user));
        when(hasher.matches("mala", TestUsers.PASSWORD_HASH)).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginCommand("maria", "mala", IP)))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(twoFactors, challenges);
    }

    @Test
    void correctTwoFactorCodeOpensASessionAndConsumesTheChallenge() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(challenges.find("challenge-1")).thenReturn(Optional.of(user.getId()));
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(enabled(user.getId())));
        when(codeChecker.matchesCodeOrBackup(user.getId(), SECRET, "123456")).thenReturn(true);
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(sessions.create(eq(user.getId()), any())).thenReturn("token-123");

        var result = service.loginWithTwoFactor(new TwoFactorLoginCommand("challenge-1", "123456", IP));

        assertThat(result.token()).isEqualTo("token-123");
        verify(challenges).delete("challenge-1");
        verify(limiter).reset(TWO_FACTOR_FAILURES_PER_USER, user.getId().toString());
    }

    @Test
    void wrongTwoFactorCodeIsCountedForUserAndIpAndKeepsTheChallenge() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(challenges.find("challenge-1")).thenReturn(Optional.of(user.getId()));
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(enabled(user.getId())));
        when(codeChecker.matchesCodeOrBackup(user.getId(), SECRET, "000000")).thenReturn(false);

        assertThatThrownBy(
                () -> service.loginWithTwoFactor(new TwoFactorLoginCommand("challenge-1", "000000", IP)))
                .isInstanceOf(InvalidTwoFactorCodeException.class);

        verify(limiter).recordFailure(TWO_FACTOR_FAILURES_PER_USER, user.getId().toString());
        verify(limiter).recordFailure(LOGIN_FAILURES_PER_IP, IP);
        verify(challenges, never()).delete(any());
        verify(sessions, never()).create(any());
    }

    @Test
    void expiredOrUnknownChallengeIsRejected() {
        when(challenges.find("caducado")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loginWithTwoFactor(new TwoFactorLoginCommand("caducado", "123456", IP)))
                .isInstanceOf(InvalidTwoFactorCodeException.class);

        verify(limiter).recordFailure(LOGIN_FAILURES_PER_IP, IP);
        verifyNoInteractions(codeChecker, sessions);
    }

    @Test
    void userBlockedForTwoFactorFailuresCannotEvenTryTheCode() {
        var user = TestUsers.user(UserStatus.ACTIVE);
        when(challenges.find("challenge-1")).thenReturn(Optional.of(user.getId()));
        when(limiter.blockedFor(LOGIN_FAILURES_PER_IP, IP)).thenReturn(Optional.empty());
        when(limiter.blockedFor(TWO_FACTOR_FAILURES_PER_USER, user.getId().toString()))
                .thenReturn(Optional.of(Duration.ofMinutes(10)));

        assertThatThrownBy(
                () -> service.loginWithTwoFactor(new TwoFactorLoginCommand("challenge-1", "123456", IP)))
                .isInstanceOf(TooManyRequestsException.class);
        verifyNoInteractions(codeChecker, sessions);
    }

    @Test
    void accountSuspendedBetweenTheTwoStepsGets403() {
        var user = TestUsers.user(UserStatus.SUSPENDED);
        when(challenges.find("challenge-1")).thenReturn(Optional.of(user.getId()));
        when(twoFactors.findByUserId(user.getId())).thenReturn(Optional.of(enabled(user.getId())));
        when(codeChecker.matchesCodeOrBackup(user.getId(), SECRET, "123456")).thenReturn(true);
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(
                () -> service.loginWithTwoFactor(new TwoFactorLoginCommand("challenge-1", "123456", IP)))
                .isInstanceOf(AccountNotActiveException.class);
        verify(sessions, never()).create(any());
    }

    private static TwoFactor enabled(UUID userId) {
        return new TwoFactor(userId, SECRET, Instant.parse("2026-01-01T10:00:00Z"));
    }
}
