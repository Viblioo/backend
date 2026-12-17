package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.event.ChangeParticipantRoleCommand;
import com.revibe.backend.application.ports.input.event.ChangeParticipantRoleUseCase;
import com.revibe.backend.application.ports.input.event.InviteParticipantCommand;
import com.revibe.backend.application.ports.input.event.InviteParticipantUseCase;
import com.revibe.backend.application.ports.input.event.ListParticipantQuery;
import com.revibe.backend.application.ports.input.event.ListParticipantUseCase;
import com.revibe.backend.application.ports.input.event.RemoveParticipantCommand;
import com.revibe.backend.application.ports.input.event.RemoveParticipantUseCase;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ChangeParticipantRoleRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.InviteParticipantsRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.InviteParticipantsResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ParticipantResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Participants", description = "Participantes de un evento: listado, invitaciones, expulsiones y roles")
@RestController
@RequestMapping("/api/v1/events/{eventId}/participants")
@RequiredArgsConstructor
public class ParticipantController {

    private final ListParticipantUseCase listParticipantUseCase;
    private final InviteParticipantUseCase inviteParticipantUseCase;
    private final RemoveParticipantUseCase removeParticipantUseCase;
    private final ChangeParticipantRoleUseCase changeParticipantRoleUseCase;

    @Operation(summary = "Listar participantes", description = "Participantes del evento por orden de llegada. accepted (quién va): cualquiera que pueda ver el evento, si no 404. invited (pendientes): solo participantes. requested (solicitudes): solo organizadores. lastReadMessageId solo si participas.")
    @ApiResponse(responseCode = "200", description = "Los participantes")
    @ApiResponse(responseCode = "400", description = "Estado no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas en el evento o no lo organizas", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe o no puedes verlo", content = @Content(mediaType = "application/problem+json"))
    @GetMapping
    public ResponseEntity<List<ParticipantResponse>> list(@PathVariable
    UUID eventId,
            @Parameter(description = "accepted, invited o requested") @RequestParam(defaultValue = "accepted")
            String status,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var views = listParticipantUseCase.list(new ListParticipantQuery(eventId, userId, parseStatus(status)));
        return ResponseEntity.ok(views.stream().map(ParticipantResponse::from).toList());
    }

    @Operation(summary = "Invitar", description = "Invita a amigos al evento. Devuelve a quién se ha invitado y a quién no, con el motivo. En eventos privados solo invitan los organizadores.")
    @ApiResponse(responseCode = "200", description = "Resultado de la invitación")
    @ApiResponse(responseCode = "400", description = "Lista vacía o de más de 20", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No participas, no organizas un evento privado, o está cancelado o empezado", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/invitations")
    public ResponseEntity<InviteParticipantsResponse> invite(@PathVariable
    UUID eventId, @Valid @RequestBody
    InviteParticipantsRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = inviteParticipantUseCase
                .invite(new InviteParticipantCommand(eventId, userId, request.userIds()));
        return ResponseEntity.ok(InviteParticipantsResponse.from(result));
    }

    @Operation(summary = "Quitar participante", description = "Expulsa a un participante o cancela su invitación. Solo organizadores; a un admin solo lo quita el owner. "
            + "El expulsado no puede volver a unirse salvo que un organizador le invite otra vez.")
    @ApiResponse(responseCode = "204", description = "Participante quitado")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No puedes quitar a este participante", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Esa persona ya no está en el evento", content = @Content(mediaType = "application/problem+json"))
    @DeleteMapping("/{targetUserId}")
    public ResponseEntity<Void> remove(@PathVariable
    UUID eventId, @PathVariable
    UUID targetUserId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        removeParticipantUseCase.remove(new RemoveParticipantCommand(eventId, userId, targetUserId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Dar o quitar el rol de admin", description = "admin: lo da el owner o un admin a alguien que ya está en el plan. member: quita el rol de admin, solo el owner. El rol del owner no se puede cambiar. Pedir el rol que ya tiene no es un error.")
    @ApiResponse(responseCode = "204", description = "Rol cambiado (o ya lo tenía)")
    @ApiResponse(responseCode = "400", description = "Rol no válido", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No puedes cambiar el rol de este participante", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe o esa persona no participa en él", content = @Content(mediaType = "application/problem+json"))
    @PutMapping("/{targetUserId}/role")
    public ResponseEntity<Void> changeRole(@PathVariable
    UUID eventId, @PathVariable
    UUID targetUserId, @Valid @RequestBody
    ChangeParticipantRoleRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        changeParticipantRoleUseCase
                .changeRole(new ChangeParticipantRoleCommand(eventId, userId, targetUserId, request.toRole()));
        return ResponseEntity.noContent().build();
    }

    /** Solo accepted, invited y requested: left, declined y removed no se listan. */
    private static ParticipantStatus parseStatus(String status) {
        return switch (status.toLowerCase(Locale.ROOT)) {
            case "accepted" -> ParticipantStatus.ACCEPTED;
            case "invited" -> ParticipantStatus.INVITED;
            case "requested" -> ParticipantStatus.REQUESTED;
            default -> throw new InvalidEventDataException("status",
                    "Estado no válido: usa accepted, invited o requested");
        };
    }
}
