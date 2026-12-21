package com.revibe.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.application.service.auth.CleanupPendingAccountsService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CleanupPendingAccountsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T03:30:00Z");

    @Mock
    private UserRepositoryPort users;

    @Test
    void deletesPendingAccountsOlderThanTheTtl() {
        var service = new CleanupPendingAccountsService(users, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofDays(7));
        when(users.deletePendingCreatedBefore(Instant.parse("2026-12-14T03:30:00Z"))).thenReturn(3);

        assertThat(service.cleanup()).isEqualTo(3);

        verify(users).deletePendingCreatedBefore(Instant.parse("2026-12-14T03:30:00Z"));
    }
}
