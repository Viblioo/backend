package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.moderation.ModerationUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Banear se hace al resolver una denuncia (ModerationController); aquí solo se deshace. */
@Tag(name = "Moderation")
@RestController
@RequestMapping("/api/v1/moderation/users")
@RequiredArgsConstructor
public class UserBanController {

    private final ModerationUseCase moderationUseCase;

    @Operation(summary = "Quitar el baneo (moderadores)", description = "La cuenta vuelve a estar activa y puede iniciar sesión. Las denuncias que se cerraron no se reabren.")
    @ApiResponse(responseCode = "204", description = "Cuenta activa otra vez")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres moderador", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "No existe o no está baneado", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{userId}/unban")
    public ResponseEntity<Void> unban(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        moderationUseCase.unban(me, userId);
        return ResponseEntity.noContent().build();
    }
}
