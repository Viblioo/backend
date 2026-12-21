package com.revibe.backend.application.service.social;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.social.CancelFollowRequestCommand;
import com.revibe.backend.application.ports.input.social.FollowRequestUseCase;
import com.revibe.backend.application.ports.input.social.RespondFollowRequestCommand;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialLockPort;
import com.revibe.backend.domain.exception.SocialRelationNotFoundException;
import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.domain.model.NotificationType;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cada transición coge antes el candado de la pareja y después lee la solicitud: si aceptar y cancelar llegan a la vez,
 * la segunda ve el estado que dejó la primera y falla con 409 en vez de pisarlo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FollowRequestService implements FollowRequestUseCase {

    private final FollowRequestRepositoryPort requestRepository;
    private final FollowGraph followGraph;
    private final SocialLockPort lock;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    @Transactional
    public FollowRequest accept(RespondFollowRequestCommand command) {
        lock.lockPairOfRequest(command.requestId());
        return accept(findReceivedBy(command.receiverId(), command.requestId()));
    }

    @Override
    @Transactional
    public FollowRequest reject(RespondFollowRequestCommand command) {
        lock.lockPairOfRequest(command.requestId());
        FollowRequest request = findReceivedBy(command.receiverId(), command.requestId());
        request.reject(Instant.now(clock));
        log.info("{} rechaza la solicitud de seguimiento {}", command.receiverId(), request.getId());
        return requestRepository.save(request);
    }

    @Override
    @Transactional
    public FollowRequest cancel(CancelFollowRequestCommand command) {
        lock.lockPairOfRequest(command.requestId());
        FollowRequest request = find(command.requestId(), r -> r.getSenderId().equals(command.senderId()));
        request.cancel(Instant.now(clock));
        log.info("{} cancela su solicitud de seguimiento {}", command.senderId(), request.getId());
        return requestRepository.save(request);
    }

    @Override
    @Transactional
    public void acceptAllReceived(UUID receiverId) {
        // Primero los ids y luego, ya con el candado de cada pareja, la solicitud: si entretanto se canceló (o un
        // bloqueo la canceló), findPending ya no la devuelve
        requestRepository.findPendingSenderIds(receiverId).forEach(senderId -> {
            lock.lockPair(senderId, receiverId);
            requestRepository.findPending(senderId, receiverId).ifPresent(this::accept);
        });
    }

    @Override
    public List<FollowRequest> findReceived(UUID userId) {
        return requestRepository.findPendingReceivedBy(userId);
    }

    @Override
    public List<FollowRequest> findSent(UUID userId) {
        return requestRepository.findPendingSentBy(userId);
    }

    /** Con el candado de la pareja ya cogido. */
    private FollowRequest accept(FollowRequest request) {
        request.accept(Instant.now(clock));
        FollowRequest saved = requestRepository.save(request);
        followGraph.startFollowing(saved.getSenderId(), saved.getReceiverId());
        events.publishEvent(NotificationRequest.fromUser(NotificationType.FOLLOW_ACCEPTED, saved.getSenderId(),
                saved.getReceiverId()));
        log.info("{} acepta la solicitud de seguimiento de {}", saved.getReceiverId(), saved.getSenderId());
        return saved;
    }

    /** Aceptar y rechazar: solo quien la recibió. */
    private FollowRequest findReceivedBy(UUID receiverId, UUID requestId) {
        return find(requestId, r -> r.getReceiverId().equals(receiverId));
    }

    /** La solicitud, si el usuario es quien puede tocarla. Si no, 404 igual que si no existiera. */
    private FollowRequest find(UUID requestId, Predicate<FollowRequest> canTouch) {
        return requestRepository.findById(requestId)
                .filter(canTouch)
                .orElseThrow(SocialRelationNotFoundException::followRequest);
    }
}
