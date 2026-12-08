package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.NotEventOrganizerException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Comprobaciones que comparten los casos de uso del interior de un evento (participantes, y más adelante Tricount y
 * álbum): el evento existe y el usuario es participante aceptado (u organizador).
 */
@Component
@RequiredArgsConstructor
public class EventMemberAccess {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;

    /**
     * Devuelve la fila del usuario si es participante aceptado. EventNotFoundException si el evento no existe y
     * EventAccessDeniedException si no tiene fila o no está ACCEPTED (invitado sin aceptar, se fue...).
     */
    public EventParticipant requireAccepted(UUID eventId, UUID userId) {
        return requireAcceptedMember(eventId, userId).me();
    }

    /** Como requireAccepted, pero devuelve también el evento (moneda, estado...) para no leerlo dos veces. */
    public EventMember requireAcceptedMember(UUID eventId, UUID userId) {
        Event event = eventRepository.findById(eventId).orElseThrow(EventNotFoundException::new);

        EventParticipant me = participantRepository.findByEventAndUser(eventId, userId)
                .filter(EventParticipant::isAccepted)
                .orElseThrow(EventAccessDeniedException::new);
        return new EventMember(event, me);
    }

    /** Como requireAccepted, y además owner o admin. Si no lo es, NotEventOrganizerException. */
    public EventParticipant requireOrganizer(UUID eventId, UUID userId) {
        EventParticipant participant = requireAccepted(eventId, userId);
        if (!participant.isOrganizer()) {
            throw new NotEventOrganizerException();
        }
        return participant;
    }
}
