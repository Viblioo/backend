package com.revibe.backend.application.service.event;

import com.revibe.backend.application.ports.input.event.ChangeParticipantRoleCommand;
import com.revibe.backend.application.ports.input.event.ChangeParticipantRoleUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.ParticipantNotFoundException;
import com.revibe.backend.domain.model.EventParticipant;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dar o quitar el rol de admin. Las reglas están en EventParticipant.changeRoleBy. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChangeParticipantRoleService implements ChangeParticipantRoleUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void changeRole(ChangeParticipantRoleCommand command) {
        // Bloquea la fila del evento hasta el commit, como join, leave y remove
        eventRepository.findByIdForUpdate(command.eventId()).orElseThrow(EventNotFoundException::new);

        EventParticipant actor = participantRepository.findByEventAndUser(command.eventId(), command.actorId())
                .filter(EventParticipant::isAccepted)
                .orElseThrow(EventAccessDeniedException::new);
        EventParticipant target = participantRepository.findByEventAndUser(command.eventId(), command.targetUserId())
                .orElseThrow(ParticipantNotFoundException::new);

        if (target.changeRoleBy(actor, command.newRole(), Instant.now(clock))) {
            participantRepository.save(target);
            log.info("{} cambia el rol de {} en el evento {} a {}", command.actorId(), command.targetUserId(),
                    command.eventId(), command.newRole());
        }
    }
}
