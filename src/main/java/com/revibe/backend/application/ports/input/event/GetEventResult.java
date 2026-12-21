package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import org.springframework.lang.Nullable;

/**
 * Resultado de ver un evento: el evento, la URL de su portada (si tiene), cuántos participantes aceptados e invitados
 * tiene y el rol y estado del que lo mira (null si no tiene fila en el evento).
 */
public record GetEventResult(Event event, @Nullable
String coverUrl, long acceptedCount, long invitedCount, @Nullable
ParticipantRole viewerRole, @Nullable
ParticipantStatus viewerStatus) {

    // Evita que la URL firmada acabe en los logs si alguien hace log.info(result)
    @Override
    public String toString() {
        return "GetEventResult[eventId=%s]".formatted(event.getId());
    }
}
