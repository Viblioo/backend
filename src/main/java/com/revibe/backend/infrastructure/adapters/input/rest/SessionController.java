package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.account.SessionsUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.SessionResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.security.BearerToken;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Account", description = "Cuenta: sesiones, email y borrado")
@RestController
@RequestMapping("/api/v1/users/me/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionsUseCase sessionsUseCase;

    @Operation(summary = "Sesiones activas", description = "Dispositivos con la sesión abierta, el usado más "
            + "recientemente primero. current marca este.")
    @ApiResponse(responseCode = "200", description = "Las sesiones")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping
    public List<SessionResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Parameter(hidden = true) @RequestHeader(HttpHeaders.AUTHORIZATION)
            String authorization) {
        return sessionsUseCase.list(userId, BearerToken.from(authorization).orElseThrow())
                .stream()
                .map(SessionResponse::from)
                .toList();
    }

    @Operation(summary = "Cerrar una sesión", description = "Cierra la sesión de otro dispositivo. Para cerrar la de "
            + "este, usa POST /auth/logout.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe, ya caducó o no es tuya", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> revoke(@PathVariable
    String sessionId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        sessionsUseCase.revoke(userId, sessionId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Cerrar las demás sesiones", description = "Cierra la sesión en todos los dispositivos menos "
            + "este.")
    @ApiResponse(responseCode = "204", description = "Sesiones cerradas")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @DeleteMapping
    public ResponseEntity<Void> revokeOthers(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID userId,
            @Parameter(hidden = true) @RequestHeader(HttpHeaders.AUTHORIZATION)
            String authorization) {
        sessionsUseCase.revokeOthers(userId, BearerToken.from(authorization).orElseThrow());
        return ResponseEntity.noContent().build();
    }
}
