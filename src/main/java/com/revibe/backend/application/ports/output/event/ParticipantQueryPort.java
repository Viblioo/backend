package com.revibe.backend.application.ports.output.event;

import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.List;
import java.util.UUID;

/** Lecturas de participantes junto con sus datos públicos, para mostrarlos (pestaña Participantes). */
public interface ParticipantQueryPort {

    /**
     * Participantes del evento en ese estado, en una consulta. Solo usuarios ACTIVE y sin nadie con un bloqueo con
     * {@code viewerId} en ningún sentido. Por orden de llegada (created_at de la fila). Como mucho 500.
     */
    List<ParticipantSummary> findByEvent(UUID eventId, ParticipantStatus status, UUID viewerId);
}
