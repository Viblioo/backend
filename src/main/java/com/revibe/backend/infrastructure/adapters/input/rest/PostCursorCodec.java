package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.domain.exception.InvalidPostDataException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * El cursor de las publicaciones viaja como texto opaco: Base64 URL-safe de "createdAt|id". El cliente no lo
 * interpreta.
 */
public final class PostCursorCodec {

    private PostCursorCodec() {
    }

    @Nullable
    public static String encode(@Nullable
    PostCursor cursor) {
        if (cursor == null) {
            return null;
        }
        String raw = cursor.createdAt() + "|" + cursor.id();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Nullable
    public static PostCursor decode(@Nullable
    String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value.strip()), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", 2);
            return new PostCursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
        } catch (RuntimeException e) {
            throw new InvalidPostDataException("cursor", "Cursor no válido");
        }
    }
}
