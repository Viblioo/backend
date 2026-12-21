package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.social.CancelFollowRequestCommand;
import com.revibe.backend.application.ports.input.social.FollowRequestUseCase;
import com.revibe.backend.application.ports.input.social.RespondFollowRequestCommand;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.FollowRequestResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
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

/**
 * Solicitudes para seguir cuentas privadas. Se crean con POST /users/{id}/follow. El receptor las acepta o rechaza; el
 * emisor las cancela. Si no eres quien puede tocarla, 404 como si no existiera.
 */
@Tag(name = "Social", description = "Seguimientos, solicitudes de seguimiento, amigos y bloqueos")
@RestController
@RequestMapping("/api/v1/follow-requests")
@RequiredArgsConstructor
public class FollowRequestController {

    private final FollowRequestUseCase followRequestUseCase;

    @Operation(summary = "Solicitudes recibidas", description = "Pendientes, las más recientes primero.")
    @ApiResponse(responseCode = "200", description = "Solicitudes pendientes que te han enviado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/received")
    public List<FollowRequestResponse> received(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me) {
        return followRequestUseCase.findReceived(me).stream().map(FollowRequestResponse::from).toList();
    }

    @Operation(summary = "Solicitudes enviadas", description = "Pendientes, las más recientes primero.")
    @ApiResponse(responseCode = "200", description = "Solicitudes pendientes que has enviado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/sent")
    public List<FollowRequestResponse> sent(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me) {
        return followRequestUseCase.findSent(me).stream().map(FollowRequestResponse::from).toList();
    }

    @Operation(summary = "Aceptar solicitud", description = "Solo quien la recibió. El emisor pasa a seguirte y, si "
            + "tú ya le seguías, pasáis a ser amigos.")
    @ApiResponse(responseCode = "200", description = "Solicitud aceptada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe o no la has recibido tú", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya no está pendiente", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{requestId}/accept")
    public FollowRequestResponse accept(@PathVariable
    UUID requestId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return FollowRequestResponse.from(followRequestUseCase.accept(new RespondFollowRequestCommand(me, requestId)));
    }

    @Operation(summary = "Rechazar solicitud", description = "Solo quien la recibió.")
    @ApiResponse(responseCode = "200", description = "Solicitud rechazada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe o no la has recibido tú", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya no está pendiente", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{requestId}/reject")
    public FollowRequestResponse reject(@PathVariable
    UUID requestId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        return FollowRequestResponse.from(followRequestUseCase.reject(new RespondFollowRequestCommand(me, requestId)));
    }

    @Operation(summary = "Cancelar solicitud", description = "Solo quien la envió.")
    @ApiResponse(responseCode = "204", description = "Solicitud cancelada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe o no la has enviado tú", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya no está pendiente", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{requestId}")
    public ResponseEntity<Void> cancel(@PathVariable
    UUID requestId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        followRequestUseCase.cancel(new CancelFollowRequestCommand(me, requestId));
        return ResponseEntity.noContent().build();
    }
}
