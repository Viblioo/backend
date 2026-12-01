package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.social.BlockUseCase;
import com.revibe.backend.application.ports.input.social.SocialTargetCommand;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UserIdsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Social", description = "Seguimientos, solicitudes de seguimiento, amigos y bloqueos")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class BlockController {

    private final BlockUseCase blockUseCase;

    @Operation(summary = "Bloquear usuario", description = "Deja de haber follows en los dos sentidos, amistad y "
            + "solicitudes pendientes entre los dos. Bloquear a alguien ya bloqueado no hace nada.")
    @ApiResponse(responseCode = "204", description = "Usuario bloqueado")
    @ApiResponse(responseCode = "400", description = "Intentas bloquearte a ti mismo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "El usuario no existe", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{userId}/block")
    public ResponseEntity<Void> block(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        blockUseCase.block(new SocialTargetCommand(me, userId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Desbloquear usuario", description = "No restaura los follows que rompió el bloqueo. "
            + "Desbloquear a alguien no bloqueado no hace nada.")
    @ApiResponse(responseCode = "204", description = "Usuario desbloqueado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @DeleteMapping("/{userId}/block")
    public ResponseEntity<Void> unblock(@PathVariable
    UUID userId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        blockUseCase.unblock(new SocialTargetCommand(me, userId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Usuarios bloqueados", description = "A quién has bloqueado tú.")
    @ApiResponse(responseCode = "200", description = "Ids de los usuarios bloqueados")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/me/blocked")
    public UserIdsResponse blocked(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me) {
        return new UserIdsResponse(blockUseCase.findBlocked(me));
    }
}
