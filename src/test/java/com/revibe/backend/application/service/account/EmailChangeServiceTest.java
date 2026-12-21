package com.revibe.backend.application.service.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.EmailChangeCodeRequestedEvent;
import com.revibe.backend.application.event.EmailChangedEvent;
import com.revibe.backend.application.ports.output.auth.EmailChangeCodePort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.user.MyProfiles;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.exception.UserAlreadyExistsException;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import com.revibe.backend.support.TestUsers;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class EmailChangeServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");

    @Mock
    private MyProfiles myProfiles;
    @Mock
    private UserRepositoryPort users;
    @Mock
    private PasswordConfirmation passwordConfirmation;
    @Mock
    private EmailChangeCodePort codes;
    @Mock
    private RateLimiterPort rateLimiter;
    @Mock
    private ApplicationEventPublisher events;

    private EmailChangeService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new EmailChangeService(myProfiles, users, passwordConfirmation, codes, rateLimiter, events,
                Clock.fixed(NOW, ZoneOffset.UTC));
        user = TestUsers.user(UserStatus.ACTIVE);
    }

    @Test
    void requestNormalizesAndSendsTheCodeToTheNewAddress() {
        when(myProfiles.require(user.getId())).thenReturn(user);
        when(users.existsByEmail("nuevo@revibe.test")).thenReturn(false);
        when(rateLimiter.tryAcquire(RateLimit.EMAIL_REQUESTS_PER_ADDRESS, "email-change:nuevo@revibe.test"))
                .thenReturn(Optional.empty());
        when(codes.create(user.getId(), "nuevo@revibe.test")).thenReturn("123456");

        service.request(user.getId(), "  Nuevo@ReVibe.test ", "secreta");

        verify(passwordConfirmation).check(user, "secreta");
        verify(events).publishEvent(new EmailChangeCodeRequestedEvent("nuevo@revibe.test", "123456"));
    }

    @Test
    void requestRejectsTheSameEmailAndOnesAlreadyTaken() {
        when(myProfiles.require(user.getId())).thenReturn(user);

        assertThatThrownBy(() -> service.request(user.getId(), user.getEmail().toUpperCase(), "secreta"))
                .isInstanceOf(InvalidUserDataException.class);

        when(users.existsByEmail("ocupado@revibe.test")).thenReturn(true);
        assertThatThrownBy(() -> service.request(user.getId(), "ocupado@revibe.test", "secreta"))
                .isInstanceOf(UserAlreadyExistsException.class);
        verify(codes, never()).create(any(), anyString());
    }

    @Test
    void requestIsRateLimitedPerAddress() {
        when(myProfiles.require(user.getId())).thenReturn(user);
        when(users.existsByEmail("nuevo@revibe.test")).thenReturn(false);
        when(rateLimiter.tryAcquire(RateLimit.EMAIL_REQUESTS_PER_ADDRESS, "email-change:nuevo@revibe.test"))
                .thenReturn(Optional.of(Duration.ofMinutes(5)));

        assertThatThrownBy(() -> service.request(user.getId(), "nuevo@revibe.test", "secreta"))
                .isInstanceOf(TooManyRequestsException.class);
        verify(codes, never()).create(any(), anyString());
    }

    @Test
    void confirmWithTheRightCodeChangesTheEmailAndWarnsTheOldOne() {
        when(myProfiles.requireForUpdate(user.getId())).thenReturn(user);
        when(codes.verify(user.getId(), "123456")).thenReturn(Optional.of("nuevo@revibe.test"));

        String email = service.confirm(user.getId(), " 123456 ");

        assertThat(email).isEqualTo("nuevo@revibe.test");
        verify(users).updateEmail(user.getId(), "nuevo@revibe.test", NOW);
        verify(events).publishEvent(new EmailChangedEvent(user.getEmail(), "nuevo@revibe.test"));
    }

    @Test
    void confirmWithAWrongCodeChangesNothing() {
        when(myProfiles.requireForUpdate(user.getId())).thenReturn(user);
        when(codes.verify(user.getId(), "000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirm(user.getId(), "000000"))
                .isInstanceOf(InvalidUserDataException.class);
        verify(users, never()).updateEmail(any(), anyString(), any());
    }

    @Test
    void requestRejectsMalformedEmails() {
        when(myProfiles.require(user.getId())).thenReturn(user);

        for (String bad : new String[]{"", "sin-arroba", "@x.com", "a@", "a@b@c.com", "a b@c.com"}) {
            assertThatThrownBy(() -> service.request(user.getId(), bad, "secreta")).as(bad)
                    .isInstanceOf(InvalidUserDataException.class);
        }
        verify(codes, never()).create(any(), anyString());
    }
}
