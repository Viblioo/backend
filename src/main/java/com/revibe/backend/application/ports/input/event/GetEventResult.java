package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.Event;

/** Resultado de ver un evento: el evento y la URL de su portada (si tiene). */
public record GetEventResult(Event event, String coverUrl) {

    // Evita que la URL firmada acabe en los logs si alguien hace log.info(result)
    @Override
    public String toString() {
        return "GetEventResult[eventId=%s]".formatted(event.getId());
    }
}
