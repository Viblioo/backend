package com.revibe.backend.application.ports.output.notification;

import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Una fila de la actividad.
 *
 * @param actor
 *            el último que lo ha hecho; null si no es de nadie (álbum revelado)
 * @param actorCount
 *            cuántas personas distintas hay detrás, contando a actor
 */
public record NotificationEntry(UUID id, NotificationType type, @Nullable
PublicUser actor, int actorCount, NotificationEntityType entityType, UUID entityId, Map<String, String> data,
        boolean read, Instant createdAt) {
}
