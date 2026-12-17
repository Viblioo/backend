package com.revibe.backend.infrastructure.adapters.input.rest;

import com.revibe.backend.application.ports.input.event.CreateEventCommand;
import com.revibe.backend.application.ports.input.event.CreateEventUseCase;
import com.revibe.backend.application.ports.input.event.DeclineInvitationCommand;
import com.revibe.backend.application.ports.input.event.DeclineInvitationUseCase;
import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.input.event.JoinEventCommand;
import com.revibe.backend.application.ports.input.event.JoinEventUseCase;
import com.revibe.backend.application.ports.input.event.LeaveEventCommand;
import com.revibe.backend.application.ports.input.event.LeaveEventUseCase;
import com.revibe.backend.application.ports.input.event.ListEventsQuery;
import com.revibe.backend.application.ports.input.event.ListEventsUseCase;
import com.revibe.backend.application.ports.input.event.UpdateEventCommand;
import com.revibe.backend.application.ports.input.event.UpdateEventUseCase;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.CreateEventRequest;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.DeclineInvitationResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.EventDetailResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.EventListItemResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.EventResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.JoinEventResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.LeaveEventResponse;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.UpdateEventRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Events", description = "Creación y gestión de eventos")
@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {

    private final CreateEventUseCase createEventUseCase;
    private final UpdateEventUseCase updateEventUseCase;
    private final GetEventUseCase getEventUseCase;
    private final JoinEventUseCase joinEventUseCase;
    private final LeaveEventUseCase leaveEventUseCase;
    private final DeclineInvitationUseCase declineInvitationUseCase;
    private final ListEventsUseCase listEventsUseCase;

    @Operation(summary = "Crear evento", description = "Crea un evento activo para el usuario autenticado.")
    @ApiResponse(responseCode = "201", description = "Evento creado")
    @ApiResponse(responseCode = "400", description = "Datos del evento no válidos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @PostMapping
    public ResponseEntity<EventResponse> create(@Valid @RequestBody
    CreateEventRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var command = new CreateEventCommand(userId, request.title(), request.description(), request.categoryId(),
                request.placeName(), request.lat(), request.lon(), request.startsAt(), request.endsAt(),
                EventVisibility.valueOf(request.visibility()), request.maxParticipants(), request.coverKey(),
                request.currency());

        var result = createEventUseCase.create(command);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(EventResponse.from(result.event(), result.coverUrl()));
    }

    @Operation(summary = "Planes del mapa", description = "Eventos activos y sin terminar que puedes ver, por fecha de inicio: los tuyos, en los que estás, has pedido entrar o te han invitado, los públicos de gente a la que sigues o que te sigue o de amigos, y los de solo amigos de tus amigos. Nunca con bloqueos.")
    @ApiResponse(responseCode = "200", description = "Los planes")
    @ApiResponse(responseCode = "400", description = "limit fuera de 1..100", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @GetMapping
    public ResponseEntity<List<EventListItemResponse>> list(
            @Parameter(description = "Cuántos planes (por defecto 50, máximo 100)") @RequestParam(required = false)
            Integer limit,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var items = listEventsUseCase.list(new ListEventsQuery(userId, limit));
        return ResponseEntity.ok(items.stream().map(EventListItemResponse::from).toList());
    }

    @Operation(summary = "Ver evento", description = "Devuelve un evento si el usuario autenticado puede verlo, con cuántos participantes aceptados e invitados tiene y el rol y estado del que lo mira.")
    @ApiResponse(responseCode = "200", description = "El evento")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "El evento no existe o no puedes verlo", content = @Content(mediaType = "application/problem+json"))
    @GetMapping("/{eventId}")
    public ResponseEntity<EventDetailResponse> get(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = getEventUseCase.get(new GetEventQuery(eventId, userId));
        return ResponseEntity.ok(EventDetailResponse.from(result));
    }

    @Operation(summary = "Editar evento", description = "Cambia solo los campos que vienen en el cuerpo. Solo el owner y los admins.")
    @ApiResponse(responseCode = "200", description = "Evento actualizado")
    @ApiResponse(responseCode = "400", description = "Datos del evento no válidos", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No eres el owner ni un admin", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe o no puedes verlo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "El evento está cancelado o ya ha terminado", content = @Content(mediaType = "application/problem+json"))
    @PatchMapping("/{eventId}")
    public ResponseEntity<EventResponse> update(@PathVariable
    UUID eventId, @Valid @RequestBody
    UpdateEventRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var command = new UpdateEventCommand(eventId, userId, request.title(), request.description(),
                request.placeName(), request.lat(), request.lon(), request.startsAt(), request.endsAt(),
                request.visibility() != null ? EventVisibility.valueOf(request.visibility()) : null,
                request.maxParticipants(), request.currency(), request.coverKey(), request.categoryId());

        var result = updateEventUseCase.update(command);

        return ResponseEntity.ok(EventResponse.from(result.event(), result.coverUrl()));
    }

    @Operation(summary = "Unirse a un evento", description = "Une al usuario autenticado al evento, o acepta su invitación si la tiene.")
    @ApiResponse(responseCode = "200", description = "Te has unido al evento")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "403", description = "No puedes unirte (cancelado, empezado, solo amigos o solo invitados)", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "404", description = "El evento no existe o no puedes verlo", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "Ya participas o el evento está completo", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{eventId}/join")
    public ResponseEntity<JoinEventResponse> join(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = joinEventUseCase.join(new JoinEventCommand(eventId, userId));
        return ResponseEntity.ok(JoinEventResponse.from(result));
    }

    @Operation(summary = "Abandonar un evento", description = "Abandona el evento al que estás participando.")
    @ApiResponse(responseCode = "200", description = "Has abandonado el evento")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "No participas o eres el organizador", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{eventId}/leave")
    public ResponseEntity<LeaveEventResponse> leave(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = leaveEventUseCase.leave(new LeaveEventCommand(eventId, userId));
        return ResponseEntity.ok(LeaveEventResponse.from(result));
    }

    @Operation(summary = "Rechazar invitación", description = "El usuario autenticado rechaza su invitación al evento. Para aceptarla, usa join.")
    @ApiResponse(responseCode = "200", description = "Invitación rechazada")
    @ApiResponse(responseCode = "401", description = "Sin token o token no válido")
    @ApiResponse(responseCode = "404", description = "El evento no existe", content = @Content(mediaType = "application/problem+json"))
    @ApiResponse(responseCode = "409", description = "No tienes una invitación pendiente", content = @Content(mediaType = "application/problem+json"))
    @PostMapping("/{eventId}/decline")
    public ResponseEntity<DeclineInvitationResponse> decline(@PathVariable
    UUID eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal
            UUID userId) {
        var result = declineInvitationUseCase.decline(new DeclineInvitationCommand(eventId, userId));
        return ResponseEntity.ok(DeclineInvitationResponse.from(result));
    }
}
