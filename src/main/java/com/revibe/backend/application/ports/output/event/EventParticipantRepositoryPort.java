package com.revibe.backend.application.ports.output.event;

import com.revibe.backend.domain.model.EventParticipant;
import java.util.Optional;
import java.util.UUID;

public interface EventParticipantRepositoryPort {

    /** La fila de {@code userId} en el evento, tenga el estado que tenga (invited, left...). */
    Optional<EventParticipant> findByEventAndUser(UUID eventId, UUID userId);

    /** Inserta o actualiza la fila (la clave es event_id + user_id). */
    EventParticipant save(EventParticipant participant);

    /** Participantes con estado 'accepted' (owner incluido). */
    long countAccepted(UUID eventId);
}
