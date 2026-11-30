package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.Event;

/** Resultado de editar un evento: el evento actualizado y la URL de su portada (si tiene). */
public record UpdateEventResult(Event event, String coverUrl) {

    // Evita que la URL firmada acabe en los logs si alguien hace log.info(result)
    @Override
    public String toString() {
        return "UpdateEventResult[eventId=%s]".formatted(event.getId());
    }
}
