package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.moderation.ReportCommand;
import com.revibe.backend.domain.model.ReportReason;
import com.revibe.backend.domain.model.ReportTargetType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Body de POST /api/v1/reports. */
public record ReportRequest(
        @Schema(example = "photo", description = "comment es un comentario de un plan o de una foto; post_comment, el de una publicación") @NotNull @Pattern(regexp = "user|event|photo|comment|post|post_comment", message = "No se puede denunciar eso")
        String targetType,
        @NotNull
        UUID targetId,
        @Schema(example = "spam") @NotNull @Pattern(regexp = "spam|harassment|nudity|violence|hate|self_harm|impersonation|other", message = "Motivo no válido")
        String reason,
        @Schema(description = "Lo que quiera contar quien denuncia") @Size(max = 1000)
        String details) {

    public ReportCommand toCommand(UUID reporterId) {
        String text = details == null || details.isBlank() ? null : details.strip();
        return new ReportCommand(reporterId, ReportTargetType.fromKey(targetType), targetId,
                ReportReason.fromKey(reason), text);
    }

    // El texto libre puede llevar datos delicados: que no salga en los logs
    @Override
    public String toString() {
        return "ReportRequest[targetType=%s, targetId=%s, reason=%s]".formatted(targetType, targetId, reason);
    }
}
