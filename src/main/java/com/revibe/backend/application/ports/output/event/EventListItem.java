package com.revibe.backend.application.ports.output.event;

import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.ParticipantStatus;
import org.springframework.lang.Nullable;

/**
 * Un evento de la lista del mapa: el evento, cuántos aceptados tiene y el estado del que mira (null si no tiene fila).
 */
public record EventListItem(Event event, long participantCount, @Nullable
ParticipantStatus myStatus) {
}
