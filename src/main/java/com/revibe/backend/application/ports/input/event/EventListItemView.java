package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.ParticipantStatus;
import org.springframework.lang.Nullable;

/** Un plan del mapa: el evento con la URL de su portada, cuántos van y el estado del que mira (null si ninguno). */
public record EventListItemView(Event event, @Nullable
String coverUrl, long participantCount, @Nullable
ParticipantStatus myStatus) {

    // Evita que la URL firmada acabe en los logs si alguien hace log.info(view)
    @Override
    public String toString() {
        return "EventListItemView[eventId=%s]".formatted(event.getId());
    }
}
