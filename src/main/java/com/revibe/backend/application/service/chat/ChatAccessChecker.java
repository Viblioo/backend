package com.revibe.backend.application.service.chat;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Comprobación que comparten todos los casos de uso del chat: el evento existe y el usuario es participante aceptado.
 */
@Component
@RequiredArgsConstructor
public class ChatAccessChecker {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;

    /**
     * Lanza EventNotFoundException si el evento no existe y ChatNotAvailableException si el usuario no es participante
     * aceptado (invitado sin aceptar, ha salido, nunca ha estado...). El estado se lee siempre de la base de datos.
     */
    public void check(UUID eventId, UUID userId) {
        eventRepository.findById(eventId).orElseThrow(EventNotFoundException::new);

        boolean accepted = participantRepository.findStatus(eventId, userId)
                .map(status -> status == ParticipantStatus.ACCEPTED)
                .orElse(false);
        if (!accepted) {
            throw new ChatNotAvailableException();
        }
    }
}
