package com.revibe.backend.application.service.event;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.event.InviteParticipantCommand;
import com.revibe.backend.application.ports.input.event.InviteParticipantResult;
import com.revibe.backend.application.ports.input.event.InviteParticipantUseCase;
import com.revibe.backend.application.ports.input.event.InviteSkipReason;
import com.revibe.backend.application.ports.input.event.SkippedInvite;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.EventNotJoinableException;
import com.revibe.backend.domain.exception.NotEventOrganizerException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Invitar amigos a un evento. No falla por cada usuario que no se puede invitar: devuelve a quién se ha invitado y a
 * quién no, con el motivo. Las invitaciones no ocupan plaza (el aforo se comprueba en join) y no van al outbox: el
 * grafo solo sigue a quien se une.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InviteParticipantService implements InviteParticipantUseCase {

    private final EventRepositoryPort eventRepository;
    private final EventParticipantRepositoryPort participantRepository;
    private final UserQueryPort userQuery;
    private final SocialGraphPort socialGraph;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    @Transactional
    public InviteParticipantResult invite(InviteParticipantCommand command) {
        Instant now = Instant.now(clock);
        UUID inviterId = command.inviterId();

        // Bloquea la fila del evento hasta el commit, como join y leave: una invitación no se cruza con ellos
        Event event = eventRepository.findByIdForUpdate(command.eventId()).orElseThrow(EventNotFoundException::new);

        EventParticipant inviter = participantRepository.findByEventAndUser(event.getId(), inviterId)
                .filter(EventParticipant::isAccepted)
                .orElseThrow(EventAccessDeniedException::new);
        if (event.getVisibility() == EventVisibility.PRIVATE && !inviter.isOrganizer()) {
            throw new NotEventOrganizerException();
        }
        ensureInvitable(event, now);

        Set<UUID> activeIds = userQuery.findActiveByIds(command.userIds())
                .stream()
                .map(PublicUser::id)
                .collect(Collectors.toSet());

        List<UUID> invited = new ArrayList<>();
        List<SkippedInvite> skipped = new ArrayList<>();
        for (UUID userId : command.userIds()) {
            Optional<EventParticipant> existing = participantRepository.findByEventAndUser(event.getId(), userId);
            InviteSkipReason reason = skipReason(event, inviter, userId, activeIds, existing.orElse(null));
            if (reason != null) {
                skipped.add(new SkippedInvite(userId, reason));
                continue;
            }
            EventParticipant participant;
            if (existing.isPresent()) {
                participant = existing.get();
                participant.reinvite(inviterId, now); // LEFT / DECLINED / REMOVED -> INVITED, misma fila
            } else {
                participant = EventParticipant.invited(event.getId(), userId, inviterId);
            }
            participantRepository.save(participant);
            invited.add(userId);
            events.publishEvent(NotificationRequest
                    .of(NotificationType.EVENT_INVITE, userId, inviterId, NotificationEntityType.EVENT, event.getId())
                    .with(NotificationRequest.DATA_EVENT_TITLE, event.getTitle()));
        }

        log.info("{} invita al evento {}: {} invitados, {} omitidos", inviterId, event.getId(), invited.size(),
                skipped.size());
        return new InviteParticipantResult(invited, skipped);
    }

    /** Mismas reglas que join: una invitación que no se puede aceptar no sirve. */
    private void ensureInvitable(Event event, Instant now) {
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw EventNotJoinableException.cancelled();
        }
        if (!event.getStartsAt().isAfter(now)) {
            throw EventNotJoinableException.alreadyStarted();
        }
    }

    /**
     * La primera regla que falla, o null si se le puede invitar. NOT_AVAILABLE junta no existe, no activo y bloqueo
     * (con quien invita o con el owner), para no revelar bloqueos.
     */
    @Nullable
    private InviteSkipReason skipReason(Event event, EventParticipant inviter, UUID userId, Set<UUID> activeIds,
            @Nullable
            EventParticipant existing) {
        UUID inviterId = inviter.getUserId();
        if (userId.equals(inviterId)) {
            return InviteSkipReason.SELF;
        }
        if (!activeIds.contains(userId)
                || socialGraph.isBlockedEitherWay(inviterId, userId)
                || socialGraph.isBlockedEitherWay(event.getOwnerId(), userId)) {
            return InviteSkipReason.NOT_AVAILABLE;
        }
        if (!socialGraph.areFriends(inviterId, userId)) {
            return InviteSkipReason.NOT_FRIEND;
        }
        if (existing == null) {
            return null;
        }
        if (existing.isAccepted() || existing.isRequested()) {
            return InviteSkipReason.ALREADY_PARTICIPANT;
        }
        if (existing.getStatus() == ParticipantStatus.INVITED) {
            return InviteSkipReason.ALREADY_INVITED;
        }
        if (existing.isRemoved() && !inviter.isOrganizer()) {
            return InviteSkipReason.REMOVED;
        }
        return null; // LEFT, DECLINED o REMOVED: se vuelve a invitar
    }
}
