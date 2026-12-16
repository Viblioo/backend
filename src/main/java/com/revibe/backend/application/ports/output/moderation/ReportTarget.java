package com.revibe.backend.application.ports.output.moderation;

import java.util.UUID;
import org.springframework.lang.Nullable;

/** De quién es lo denunciado y en qué plan está. {@code photoId} solo en los comentarios de una foto. */
public record ReportTarget(UUID authorId, UUID eventId, @Nullable
UUID photoId) {
}
