package com.revibe.backend.application.ports.input.moderation;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * @param banUser
 *            además de la acción, banea a la persona denunciada o al autor de lo denunciado. No vale con DISMISS
 */
public record ResolveReportCommand(UUID moderatorId, UUID reportId, ModerationAction action, boolean banUser,
        @Nullable
        String note) {
}
