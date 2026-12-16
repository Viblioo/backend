package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.output.notification.NotificationCursor;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Cursor de la actividad: Base64 URL-safe de "createdAt|id". Opaco para el cliente. */
public final class NotificationCursorCodec {

    private NotificationCursorCodec() {
    }

    public static @Nullable String encode(@Nullable
    NotificationCursor cursor) {
        if (cursor == null) {
            return null;
        }
        String raw = cursor.createdAt() + "|" + cursor.id();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static @Nullable NotificationCursor decode(@Nullable
    String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value.strip()), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", 2);
            return new NotificationCursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
        } catch (RuntimeException e) {
            throw new InvalidUserDataException("cursor", "Cursor no válido");
        }
    }
}
