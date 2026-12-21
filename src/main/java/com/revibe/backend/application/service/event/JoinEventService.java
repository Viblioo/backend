package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.JoinEventCommand;
import com.revibe.backend.application.ports.input.event.JoinEventResult;
import com.revibe.backend.application.ports.input.event.JoinEventUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.domain.exception.AlreadyParticipantException;
import com.revibe.backend.domain.exception.EventFullException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.EventNotJoinableException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class JoinEventService implements JoinEventUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final SocialGraphPort socialGraph;
    private final GraphOutboxPort outboxRepository;
    private final Clock clock;

    @Override
    @Transactional
    public JoinEventResult join(JoinEventCommand command) {
        UUID userId = command.userId();

        // Bloquea la fila del evento hasta el commit: dos personas no pueden coger la última plaza a la vez
        var event = eventRepository.findByIdForUpdate(command.eventId()).orElseThrow(EventNotFoundException::new);
        EventParticipant existing = participantRepository.findByEventAndUser(event.getId(), userId).orElse(null);

        ensureVisibleTo(event, userId, existing);
        ensureNotRemoved(existing);
        ensureJoinable(event);
        ensureNotAlreadyIn(existing);
        ensureAllowedByVisibility(event, userId, existing);
        ensureCapacity(event);

        EventParticipant participant;
        if (existing != null) {
            participant = existing;
            participant.join(Instant.now(clock)); // INVITED / LEFT / DECLINED -> ACCEPTED, misma fila
        } else {
            participant = EventParticipant.joined(event.getId(), userId);
        }

        var saved = participantRepository.save(participant);

        // Misma transacción que el INSERT/UPDATE: o se guardan los dos o ninguno
        String payload = "{\"eventId\":\"%s\",\"userId\":\"%s\"}".formatted(saved.getEventId(), saved.getUserId());
        outboxRepository.save(OutboxEvent.pending(OutboxEventType.EVENT_JOINED, payload));

        log.info("{} se une al evento {}", saved.getUserId(), saved.getEventId());
        return new JoinEventResult(saved.getEventId(), saved.getUserId(), saved.getStatus());
    }

    /** Bloqueo con el owner, o privado sin relación previa o expulsado: 404, para él el evento no existe. */
    private void ensureVisibleTo(Event event, UUID userId, @Nullable
    EventParticipant existing) {
        if (socialGraph.isBlockedEitherWay(event.getOwnerId(), userId)) {
            throw new EventNotFoundException();
        }
        if (event.getVisibility() == EventVisibility.PRIVATE && (existing == null || existing.isRemoved())) {
            throw new EventNotFoundException();
        }
    }

    /** Un expulsado solo vuelve si un organizador le invita otra vez (y entonces ya está INVITED). */
    private void ensureNotRemoved(@Nullable
    EventParticipant existing) {
        if (existing != null && existing.isRemoved()) {
            throw EventNotJoinableException.removed();
        }
    }

    private void ensureJoinable(Event event) {
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw EventNotJoinableException.cancelled();
        }
        if (!event.getStartsAt().isAfter(Instant.now(clock))) {
            throw EventNotJoinableException.alreadyStarted();
        }
    }

    private void ensureNotAlreadyIn(@Nullable
    EventParticipant existing) {
        if (existing != null && (existing.isAccepted()
                || existing.getStatus() == ParticipantStatus.REQUESTED)) {
            throw new AlreadyParticipantException();
        }
    }

    /** Invitación abre cualquier evento. Sin ella: PUBLIC todos, FRIENDS amigos del owner, PRIVATE nadie. */
    private void ensureAllowedByVisibility(Event event, UUID userId, @Nullable
    EventParticipant existing) {
        if (existing != null && existing.isInvited()) {
            return;
        }
        switch (event.getVisibility()) {
            case PUBLIC -> {
            }
            case FRIENDS -> {
                if (!socialGraph.areFriends(event.getOwnerId(), userId)) {
                    throw EventNotJoinableException.friendsOnly();
                }
            }
            case PRIVATE -> throw EventNotJoinableException.inviteOnly();
        }
    }

    /** Después del bloqueo del evento, para que dos joins simultáneos no se pasen del aforo. */
    private void ensureCapacity(Event event) {
        if (event.getMaxParticipants() == null) {
            return;
        }
        if (participantRepository.countAccepted(event.getId()) >= event.getMaxParticipants()) {
            throw new EventFullException();
        }
    }
}
