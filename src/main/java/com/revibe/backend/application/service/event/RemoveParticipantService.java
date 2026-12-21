package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.RemoveParticipantCommand;
import com.revibe.backend.application.ports.input.event.RemoveParticipantUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.NotParticipantException;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Expulsar a un participante aceptado o cancelar una invitación. Las reglas están en EventParticipant.removeBy. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RemoveParticipantService implements RemoveParticipantUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final GraphOutboxPort outboxRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void remove(RemoveParticipantCommand command) {
        Instant now = Instant.now(clock);

        // Bloquea la fila del evento hasta el commit, como join y leave
        eventRepository.findByIdForUpdate(command.eventId()).orElseThrow(EventNotFoundException::new);

        EventParticipant actor = participantRepository.findByEventAndUser(command.eventId(), command.actorId())
                .orElseThrow(EventAccessDeniedException::new);
        EventParticipant target = participantRepository.findByEventAndUser(command.eventId(), command.targetUserId())
                .orElseThrow(NotParticipantException::new);

        boolean wasAccepted = target.isAccepted();
        target.removeBy(actor, now);
        EventParticipant saved = participantRepository.save(target);

        // Solo quien estaba dentro está en el grafo; una invitación cancelada no hay que sincronizarla
        if (wasAccepted) {
            String payload = "{\"eventId\":\"%s\",\"userId\":\"%s\"}".formatted(saved.getEventId(),
                    saved.getUserId());
            outboxRepository.save(OutboxEvent.pending(OutboxEventType.EVENT_LEFT, payload));
        }
        log.info("{} quita a {} del evento {}", command.actorId(), saved.getUserId(), saved.getEventId());
    }
}
