package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.output.album.GalleryCursor;
import com.revibe.backend.domain.exception.InvalidPhotoException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.lang.Nullable;

/** El cursor de la galería viaja como texto opaco: Base64 URL-safe de "uploadedAt|id". El cliente no lo interpreta. */
public final class GalleryCursorCodec {

    private GalleryCursorCodec() {
    }

    @Nullable
    public static String encode(@Nullable
    GalleryCursor cursor) {
        if (cursor == null) {
            return null;
        }
        String raw = cursor.uploadedAt() + "|" + cursor.id();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Nullable
    public static GalleryCursor decode(@Nullable
    String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value.strip()), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", 2);
            return new GalleryCursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
        } catch (RuntimeException e) {
            throw new InvalidPhotoException("cursor", "Cursor no válido");
        }
    }
}
