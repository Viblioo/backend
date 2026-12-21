package com.revibe.backend.application.ports.input.notification;

import com.revibe.backend.application.ports.output.notification.NotificationEntry;
import org.jspecify.annotations.Nullable;

/** Una notificación con la URL del avatar de quien la hizo ya firmada. */
public record NotificationView(NotificationEntry entry, @Nullable
String actorAvatarUrl) {
}
