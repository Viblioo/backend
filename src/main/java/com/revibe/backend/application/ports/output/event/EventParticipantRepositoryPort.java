package com.revibe.backend.application.ports.output.event;

import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.Optional;
import java.util.UUID;

public interface EventParticipantRepositoryPort {

    /** La fila de {@code userId} en el evento, tenga el estado que tenga (invited, left...). */
    Optional<EventParticipant> findByEventAndUser(UUID eventId, UUID userId);

    /**
     * Solo el estado de la fila, leído siempre de la base de datos (no de la caché de la transacción): dos llamadas
     * seguidas en la misma transacción ven lo último que se haya confirmado entre medias. Vacío si no hay fila.
     */
    Optional<ParticipantStatus> findStatus(UUID eventId, UUID userId);

    /** Inserta o actualiza la fila (la clave es event_id + user_id). */
    EventParticipant save(EventParticipant participant);

    /** Participantes con estado 'accepted' (owner incluido). */
    long countAccepted(UUID eventId);

    /**
     * Mueve last_read_message_id a {@code messageId} solo si avanza (es null o menor). Un único UPDATE condicional: si
     * dos dispositivos marcan a la vez, el puntero nunca retrocede. Devuelve si la fila cambió.
     */
    boolean advanceLastRead(UUID eventId, UUID userId, UUID messageId);

    /** Participantes del evento en ese estado (owner incluido si encaja). */
    long countByStatus(UUID eventId, ParticipantStatus status);
}
