package com.revibe.backend.application.ports.output.moderation;

import java.util.UUID;

/** De quién es lo denunciado y en qué plan está. */
public record ReportTarget(UUID authorId, UUID eventId) {
}
