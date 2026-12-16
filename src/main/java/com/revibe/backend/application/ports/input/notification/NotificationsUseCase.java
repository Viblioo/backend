package com.revibe.backend.application.ports.input.notification;

import com.revibe.backend.application.ports.output.notification.NotificationCursor;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Pantalla de actividad del usuario de la sesión. El corazón en el frontend */
public interface NotificationsUseCase {

    int DEFAULT_LIMIT = 30;
    int MAX_LIMIT = 100;

    /** De la más nueva a la más vieja. Leerlas no las marca: para eso está {@link #markRead} y {@link #markAllRead}. */
    NotificationPage list(UUID userId, @Nullable
    NotificationCursor after, @Nullable
    Integer limit);

    long unreadCount(UUID userId);

    /**
     * Al tocar una. Si está agrupada se lee el grupo entero; si ya estaba leída no hace nada.
     *
     * @throws com.revibe.backend.domain.exception.NotificationNotFoundException si no existe o es de otro usuario
     */
    void markRead(UUID userId, UUID notificationId);

    void markAllRead(UUID userId);
}
