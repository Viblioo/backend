package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.LeaveEventResult;
import java.util.Locale;
import java.util.UUID;

/** Lo que devolvemos al salir de un evento: con qué estado ha quedado el usuario (siempre "left"). */
public record LeaveEventResponse(UUID eventId, UUID userId, String status) {

    public static LeaveEventResponse from(LeaveEventResult result) {
        return new LeaveEventResponse(result.eventId(), result.userId(),
                result.status().name().toLowerCase(Locale.ROOT));
    }
}
