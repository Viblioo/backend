package com.revibe.backend.application.service.notification;

import com.revibe.backend.application.ports.input.notification.NotificationPage;
import com.revibe.backend.application.ports.input.notification.NotificationView;
import com.revibe.backend.application.ports.input.notification.NotificationsUseCase;
import com.revibe.backend.application.ports.output.notification.NotificationCursor;
import com.revibe.backend.application.ports.output.notification.NotificationEntry;
import com.revibe.backend.application.ports.output.notification.NotificationRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.NotificationNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationsService implements NotificationsUseCase {

    private final NotificationRepositoryPort notifications;
    private final FileStoragePort fileStorage;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public NotificationPage list(UUID userId, @Nullable
    NotificationCursor after, @Nullable
    Integer limit) {
        int size = limit == null ? DEFAULT_LIMIT : Math.clamp(limit, 1, MAX_LIMIT);
        // Se pide una de más para saber si hay otra página sin hacer un COUNT
        List<NotificationEntry> rows = notifications.findByUser(userId, after, size + 1);
        boolean hasMore = rows.size() > size;
        List<NotificationEntry> page = hasMore ? rows.subList(0, size) : rows;
        NotificationCursor next = null;
        if (hasMore) {
            NotificationEntry last = page.getLast();
            next = new NotificationCursor(last.createdAt(), last.id());
        }
        return new NotificationPage(page.stream().map(this::view).toList(), next);
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notifications.countUnread(userId);
    }

    @Override
    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        if (!notifications.markRead(userId, notificationId, Instant.now(clock))) {
            throw new NotificationNotFoundException();
        }
    }

    @Override
    @Transactional
    public void markAllRead(UUID userId) {
        notifications.markAllRead(userId, Instant.now(clock));
    }

    private NotificationView view(NotificationEntry entry) {
        return new NotificationView(entry,
                entry.actor() == null ? null : fileStorage.getUrl(entry.actor().avatarKey()));
    }
}
