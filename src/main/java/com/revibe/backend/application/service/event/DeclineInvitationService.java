package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.DeclineInvitationCommand;
import com.revibe.backend.application.ports.input.event.DeclineInvitationResult;
import com.revibe.backend.application.ports.input.event.DeclineInvitationUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.NoPendingInvitationException;
import com.revibe.backend.domain.model.EventParticipant;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El invitado rechaza la invitación. No bloquea el evento: solo cambia su propia fila y no afecta al aforo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeclineInvitationService implements DeclineInvitationUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final Clock clock;

    @Override
    @Transactional
    public DeclineInvitationResult decline(DeclineInvitationCommand command) {
        Instant now = Instant.now(clock);

        eventRepository.findById(command.eventId()).orElseThrow(EventNotFoundException::new);

        EventParticipant participant = participantRepository.findByEventAndUser(command.eventId(), command.userId())
                .orElseThrow(NoPendingInvitationException::new);

        participant.decline(now);
        EventParticipant saved = participantRepository.save(participant);

        log.info("{} rechaza la invitación al evento {}", saved.getUserId(), saved.getEventId());
        return new DeclineInvitationResult(saved.getEventId(), saved.getUserId(), saved.getStatus());
    }
}
