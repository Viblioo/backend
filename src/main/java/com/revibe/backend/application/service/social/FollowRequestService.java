package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.input.social.CancelFollowRequestCommand;
import com.revibe.backend.application.ports.input.social.FollowRequestUseCase;
import com.revibe.backend.application.ports.input.social.RespondFollowRequestCommand;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.domain.exception.SocialRelationNotFoundException;
import com.revibe.backend.domain.model.FollowRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FollowRequestService implements FollowRequestUseCase {

    private final FollowRequestRepositoryPort requestRepository;
    private final FollowGraph followGraph;
    private final Clock clock;

    @Override
    @Transactional
    public FollowRequest accept(RespondFollowRequestCommand command) {
        FollowRequest request = findReceivedBy(command.receiverId(), command.requestId());
        request.accept(Instant.now(clock));
        FollowRequest saved = requestRepository.save(request);
        followGraph.startFollowing(saved.getSenderId(), saved.getReceiverId());
        return saved;
    }

    @Override
    @Transactional
    public FollowRequest reject(RespondFollowRequestCommand command) {
        FollowRequest request = findReceivedBy(command.receiverId(), command.requestId());
        request.reject(Instant.now(clock));
        return requestRepository.save(request);
    }

    @Override
    @Transactional
    public FollowRequest cancel(CancelFollowRequestCommand command) {
        FollowRequest request = find(command.requestId(), r -> r.getSenderId().equals(command.senderId()));
        request.cancel(Instant.now(clock));
        return requestRepository.save(request);
    }

    @Override
    public List<FollowRequest> findReceived(UUID userId) {
        return requestRepository.findPendingReceivedBy(userId);
    }

    @Override
    public List<FollowRequest> findSent(UUID userId) {
        return requestRepository.findPendingSentBy(userId);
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
