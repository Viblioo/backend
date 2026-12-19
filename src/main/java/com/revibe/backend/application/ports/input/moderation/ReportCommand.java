package com.revibe.backend.application.ports.input.moderation;

import com.revibe.backend.domain.model.ReportReason;
import com.revibe.backend.domain.model.ReportTargetType;
import java.util.UUID;
import org.springframework.lang.Nullable;

public record ReportCommand(UUID reporterId, ReportTargetType targetType, UUID targetId, ReportReason reason, @Nullable
String details) {
}
