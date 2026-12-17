package com.revibe.backend.application.ports.output.moderation;

import com.revibe.backend.domain.model.ReportTargetType;
import java.util.UUID;

/** Sobre qué es una denuncia. */
public record ReportedTarget(ReportTargetType type, UUID id) {
}
