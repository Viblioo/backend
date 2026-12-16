package com.revibe.backend.application.ports.output.notification;

import java.time.Instant;
import java.util.UUID;

/** Posición en la actividad: la fecha de la notificación y su id (desempate). */
public record NotificationCursor(Instant createdAt, UUID id) {
}
