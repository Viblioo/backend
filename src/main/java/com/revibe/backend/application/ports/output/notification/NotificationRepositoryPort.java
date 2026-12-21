package com.revibe.backend.application.ports.output.notification;

import com.revibe.backend.application.event.NotificationRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Tabla notification. */
public interface NotificationRepositoryPort {

    /**
     * Crea la notificación o, si hay una sin leer con el mismo destinatario, tipo y entidad, la junta con ella y la
     * pone la primera. Atómico: dos a la vez acaban en la misma fila.
     */
    StoredNotification saveOrGroup(NotificationRequest request, Instant now);

    /** De la más nueva a la más vieja, sin las de gente con bloqueo con el usuario o que ya no está activa. */
    List<NotificationEntry> findByUser(UUID userId, @Nullable
    NotificationCursor after, int limit);

    /** Sin leer, con el mismo filtro que {@link #findByUser}. */
    long countUnread(UUID userId);

    /** Si ya estaba leída conserva su fecha. False si no existe o no es del usuario. */
    boolean markRead(UUID userId, UUID notificationId, Instant now);

    void markAllRead(UUID userId, Instant now);
}
