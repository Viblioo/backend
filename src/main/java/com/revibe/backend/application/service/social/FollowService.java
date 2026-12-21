package com.revibe.backend.application.service.social;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.social.FollowOutcome;
import com.revibe.backend.application.ports.input.social.FollowStats;
import com.revibe.backend.application.ports.input.social.FollowUseCase;
import com.revibe.backend.application.ports.input.social.SocialTargetCommand;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialLockPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.SocialRelationConflictException;
import com.revibe.backend.domain.exception.SocialRelationNotFoundException;
import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.domain.model.NotificationType;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Todo lo que cambia follows coge antes el candado de la pareja (ver {@link SocialLockPort}). */
@Slf4j
@Service
@RequiredArgsConstructor
public class FollowService implements FollowUseCase {

    private final FollowRepositoryPort followRepository;
    private final FollowRequestRepositoryPort requestRepository;
    private final UserRepositoryPort userRepository;
    private final FollowGraph followGraph;
    private final SocialTargets targets;
    private final SocialLockPort lock;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    @Transactional
    public FollowOutcome follow(SocialTargetCommand command) {
        UUID userId = command.userId();
        UUID targetId = command.targetId();
        // Antes de comprobar el bloqueo: un bloqueo simultáneo espera a que acabe este follow y luego lo borra
        lock.lockPair(userId, targetId);
        targets.requireReachable(userId, targetId);

        if (followRepository.exists(userId, targetId)) {
            throw SocialRelationConflictException.alreadyFollowing();
        }

        Optional<FollowRequest> pending = requestRepository.findPending(userId, targetId);
        if (userRepository.isPrivate(targetId)) {
            if (pending.isPresent()) {
                throw SocialRelationConflictException.requestAlreadySent();
            }
            FollowRequest request = requestRepository.save(FollowRequest.pending(userId, targetId));
            events.publishEvent(NotificationRequest.fromUser(NotificationType.FOLLOW_REQUEST, targetId, userId)
                    .with(NotificationRequest.DATA_REQUEST_ID, request.getId().toString()));
            log.info("{} pide seguir a {} (cuenta privada)", userId, targetId);
            return FollowOutcome.REQUESTED;
        }

        // Cuenta que era privada y ya no lo es: la solicitud que quedase pendiente se da por aceptada, no se deja viva
        // junto al follow
        pending.ifPresent(request -> {
            request.accept(Instant.now(clock));
            requestRepository.save(request);
        });
        followGraph.startFollowing(userId, targetId);
        events.publishEvent(NotificationRequest.fromUser(NotificationType.FOLLOW, targetId, userId));
        log.info("{} sigue a {}", userId, targetId);
        return FollowOutcome.FOLLOWING;
    }

    @Override
    @Transactional
    public void unfollow(SocialTargetCommand command) {
        lock.lockPair(command.userId(), command.targetId());
        if (!followGraph.stopFollowing(command.userId(), command.targetId())) {
            throw SocialRelationNotFoundException.follow();
        }
        log.info("{} deja de seguir a {}", command.userId(), command.targetId());
    }

    @Override
    @Transactional
    public void removeFollower(SocialTargetCommand command) {
        lock.lockPair(command.userId(), command.targetId());
        if (!followGraph.stopFollowing(command.targetId(), command.userId())) {
            throw SocialRelationNotFoundException.follower();
        }
        log.info("{} quita a {} de sus seguidores", command.userId(), command.targetId());
    }

    @Override
    public FollowStats stats(SocialTargetCommand command) {
        UUID targetId = command.targetId();
        // Los tuyos siempre; los de otro, solo si existe, está activo y no hay bloqueo (si no, 404 como en el resto)
        if (!command.userId().equals(targetId)) {
            targets.requireReachable(command.userId(), targetId);
        }
        return new FollowStats(followRepository.countFollowers(targetId), followRepository.countFollowing(targetId));
    }
}
