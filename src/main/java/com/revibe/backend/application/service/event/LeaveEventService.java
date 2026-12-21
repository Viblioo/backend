package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.LeaveEventCommand;
import com.revibe.backend.application.ports.input.event.LeaveEventResult;
import com.revibe.backend.application.ports.input.event.LeaveEventUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class LeaveEventService implements LeaveEventUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final GraphOutboxPort outboxRepository;
    private final Clock clock;

    @Override
    @Transactional
    public LeaveEventResult leave(LeaveEventCommand command) {
        Instant now = Instant.now(clock);

        // Bloquea la fila del evento hasta el commit, igual que JoinEventService: join y leave del mismo evento van en fila.
        // Se puede salir de cualquier evento, también cancelado o terminado (p. ej. para quitarlo de tus planes).
        eventRepository.findByIdForUpdate(command.eventId()).orElseThrow(EventNotFoundException::new);

        EventParticipant participant = participantRepository
                .findByEventAndUser(command.eventId(), command.userId())
                .orElseThrow(NotParticipantException::new);

        participant.leave(now);
        EventParticipant saved = participantRepository.save(participant);

        // Misma transacción que el UPDATE: o se guardan los dos o ninguno
        String payload = "{\"eventId\":\"%s\",\"userId\":\"%s\"}".formatted(saved.getEventId(), saved.getUserId());
        outboxRepository.save(OutboxEvent.pending(OutboxEventType.EVENT_LEFT, payload));

        log.info("{} sale del evento {}", saved.getUserId(), saved.getEventId());
        return new LeaveEventResult(saved.getEventId(), saved.getUserId(), saved.getStatus());
    }
}
