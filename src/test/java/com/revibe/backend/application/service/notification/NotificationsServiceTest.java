package com.revibe.backend.application.service.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.notification.NotificationCursor;
import com.revibe.backend.application.ports.output.notification.NotificationEntry;
import com.revibe.backend.application.ports.output.notification.NotificationRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.domain.exception.NotificationNotFoundException;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final UUID ME = UUID.randomUUID();

    @Mock
    private NotificationRepositoryPort notifications;
    @Mock
    private FileStoragePort fileStorage;

    private NotificationsService service;

    @BeforeEach
    void setUp() {
        service = new NotificationsService(notifications, fileStorage, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static NotificationEntry entry(PublicUser actor, int secondsAgo) {
        UUID entityId = UUID.randomUUID();
        return new NotificationEntry(UUID.randomUUID(), NotificationType.FOLLOW, actor, 1,
                NotificationEntityType.USER, entityId, Map.of(), false, NOW.minusSeconds(secondsAgo));
    }

    @Test
    void paginatesAndSignsTheAvatar() {
        var ana = new PublicUser(UUID.randomUUID(), "ana", "Ana", null, "avatars/a.jpg", null, false);
        List<NotificationEntry> rows = List.of(entry(ana, 1), entry(null, 2), entry(ana, 3));
        when(notifications.findByUser(ME, null, 3)).thenReturn(rows);
        when(fileStorage.getUrl("avatars/a.jpg")).thenReturn("https://s3/a.jpg");

        var page = service.list(ME, null, 2);

        assertThat(page.items()).hasSize(2);
        assertThat(page.items().get(0).actorAvatarUrl()).isEqualTo("https://s3/a.jpg");
        assertThat(page.items().get(1).actorAvatarUrl()).isNull();
        assertThat(page.next()).isEqualTo(new NotificationCursor(rows.get(1).createdAt(), rows.get(1).id()));
    }

    @Test
    void lastPageHasNoCursorAndTheLimitIsCapped() {
        when(notifications.findByUser(any(), any(), org.mockito.ArgumentMatchers.anyInt())).thenReturn(List.of());

        assertThat(service.list(ME, null, 5000).next()).isNull();
        service.list(ME, null, null);

        verify(notifications).findByUser(ME, null, 101);
        verify(notifications).findByUser(ME, null, 31);
    }

    @Test
    void marksOneAsRead() {
        UUID id = UUID.randomUUID();
        when(notifications.markRead(ME, id, NOW)).thenReturn(true);

        service.markRead(ME, id);

        verify(notifications).markRead(ME, id, NOW);
    }

    @Test
    void markingOneThatIsNotMineFails() {
        UUID id = UUID.randomUUID();
        when(notifications.markRead(ME, id, NOW)).thenReturn(false);

        assertThatThrownBy(() -> service.markRead(ME, id)).isInstanceOf(NotificationNotFoundException.class);
    }
}
