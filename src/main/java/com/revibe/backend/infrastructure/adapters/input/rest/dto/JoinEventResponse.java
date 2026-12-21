package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.JoinEventResult;
import java.util.Locale;
import java.util.UUID;

/** Lo que devolvemos al unirse a un evento: con qué estado ha quedado el usuario (hoy siempre "accepted"). */
public record JoinEventResponse(UUID eventId, UUID userId, String status) {

    public static JoinEventResponse from(JoinEventResult result) {
        return new JoinEventResponse(result.eventId(), result.userId(),
                result.status().name().toLowerCase(Locale.ROOT));
    }
}
