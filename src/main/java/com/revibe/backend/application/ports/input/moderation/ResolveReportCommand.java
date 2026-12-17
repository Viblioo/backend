package com.revibe.backend.application.ports.input.moderation;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ResolveReportCommand(UUID moderatorId, UUID reportId, ModerationAction action, @Nullable String note) {
}
