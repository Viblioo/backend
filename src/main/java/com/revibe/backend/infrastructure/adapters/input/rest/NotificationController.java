package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.notification.NotificationsUseCase;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.NotificationListResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UnreadCountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Notifications", description = "Pantalla de actividad y móviles que reciben push")
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationsUseCase notificationsUseCase;

    @Operation(summary = "Actividad", description = "De la más nueva a la más vieja. Las repetidas sin leer sobre lo "
            + "mismo vienen juntas: actor es la última persona y actorCount cuántas son. No las marca como leídas.")
    @ApiResponse(responseCode = "200", description = "Una página")
    @ApiResponse(responseCode = "400", description = "Cursor no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping
    public NotificationListResponse list(
            @Parameter(description = "nextCursor de la página anterior") @RequestParam(required = false)
            String cursor,
            @Parameter(description = "De 1 a 100 (30 por defecto)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        var page = notificationsUseCase.list(me, NotificationCursorCodec.decode(cursor), limit);
        return NotificationListResponse.from(page, NotificationCursorCodec.encode(page.next()));
    }

    @Operation(summary = "Cuántas hay sin leer", description = "Para el punto del icono de actividad.")
    @ApiResponse(responseCode = "200", description = "Número de notificaciones sin leer")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me) {
        return new UnreadCountResponse(notificationsUseCase.unreadCount(me));
    }

    @Operation(summary = "Marcar una como leída", description = "Al tocarla. Si está agrupada se lee el grupo entero. "
            + "Repetirlo no hace nada.")
    @ApiResponse(responseCode = "204", description = "Leída (o ya lo estaba)")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@PathVariable
    UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID me) {
        notificationsUseCase.markRead(me, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Marcar todas como leídas", description = "Para el botón de marcar todas.")
    @ApiResponse(responseCode = "204", description = "Todas leídas")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @PostMapping("/read")
    public ResponseEntity<Void> markAllRead(@Parameter(hidden = true) @AuthenticationPrincipal
    UUID me) {
        notificationsUseCase.markAllRead(me);
        return ResponseEntity.noContent().build();
    }
}
