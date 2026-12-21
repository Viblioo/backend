package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.moderation.ModerationAction;
import com.revibe.backend.application.ports.input.moderation.ResolveReportCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Body de POST /api/v1/moderation/reports/{id}/resolve. */
public record ResolveReportRequest(
        @Schema(example = "delete_content", description = "delete_content borra la foto, la publicación o el comentario; "
                + "mark_actioned no borra nada; dismiss descarta la denuncia") @NotNull @Pattern(regexp = "delete_content|mark_actioned|dismiss", message = "Acción no válida")
        String action,
        @Schema(description = "true para banear además a la persona denunciada o al autor de lo denunciado. No vale con dismiss")
        Boolean banUser,
        @Schema(description = "Nota interna, solo para moderadores") @Size(max = 1000)
        String note) {

    public ResolveReportCommand toCommand(UUID moderatorId, UUID reportId) {
        return new ResolveReportCommand(moderatorId, reportId, ModerationAction.fromKey(action),
                Boolean.TRUE.equals(banUser),
                note == null || note.isBlank() ? null : note.strip());
    }
}
