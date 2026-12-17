package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.moderation.ModerationUseCase;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.model.ReportStatus;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ReportListResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ResolveReportRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Moderation", description = "Denuncias")
@RestController
@RequestMapping("/api/v1/moderation/reports")
@RequiredArgsConstructor
public class ModerationController {

    private final ModerationUseCase moderationUseCase;

    @Operation(summary = "Ver denuncias (moderadores)", description = "De la más antigua a la más nueva, con lo "
            + "denunciado tal como está ahora.")
    @ApiResponse(responseCode = "200", description = "Una página")
    @ApiResponse(responseCode = "400", description = "Estado o cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres moderador", content = @Content(mediaType = "application/problem+json"))
    @GetMapping
    public ReportListResponse list(
            @Parameter(description = "open (por defecto), actioned o dismissed") @RequestParam(defaultValue = "open")
            String status,
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "De 1 a 100 (30 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        var page = moderationUseCase.list(me, parseStatus(status), ReportCursorCodec.decode(cursor), limit);
        return ReportListResponse.from(page, ReportCursorCodec.encode(page.next()));
    }

    @Operation(summary = "Resolver una denuncia (moderadores)", description = "delete_content borra la foto del álbum, "
            + "la publicación o el comentario (no vale para personas ni planes) y mark_actioned no borra nada; las dos "
            + "cierran todas las denuncias abiertas sobre lo mismo. dismiss descarta solo esta. Con banUser además "
            + "se banea al autor: se cierran sus sesiones, no puede volver a entrar y se cierran todas las denuncias "
            + "abiertas contra él y lo suyo.")
    @ApiResponse(responseCode = "204", description = "Resuelta")
    @ApiResponse(responseCode = "400", description = "Datos no válidos, o eso no se puede borrar", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres moderador, o quieres banear a uno", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "No existe esa denuncia", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya estaba resuelta", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{id}/resolve")
    public ResponseEntity<Void> resolve(@PathVariable
    UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me,
            @Valid @RequestBody
            ResolveReportRequest request) {
        moderationUseCase.resolve(request.toCommand(me, id));
        return ResponseEntity.noContent().build();
    }

    private static ReportStatus parseStatus(String status) {
        try {
            return ReportStatus.fromKey(status);
        } catch (IllegalArgumentException e) {
            throw new InvalidUserDataException("status", "Estado no válido");
        }
    }
}
