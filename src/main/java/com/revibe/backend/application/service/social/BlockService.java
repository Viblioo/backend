package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.input.social.BlockUseCase;
import com.revibe.backend.application.ports.input.social.SocialTargetCommand;
import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialLockPort;
import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.domain.model.UserBlock;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BlockService implements BlockUseCase {

    private final UserBlockRepositoryPort blockRepository;
    private final FollowRequestRepositoryPort requestRepository;
    private final FollowGraph followGraph;
    private final SocialTargets targets;
    private final SocialOutbox outbox;
    private final SocialLockPort lock;
    private final Clock clock;

    @Override
    @Transactional
    public void block(SocialTargetCommand command) {
        UUID userId = command.userId();
        UUID targetId = command.targetId();
        targets.requireOtherExisting(userId, targetId);
        // Un follow o una solicitud simultáneos esperan a este bloqueo y luego ven que hay bloqueo (404); o el bloqueo
        // espera a que acaben y luego los borra. Nunca quedan los dos.
        lock.lockPair(userId, targetId);

        // Si ya estaba bloqueado no se hace nada (idempotente)
        if (!blockRepository.exists(userId, targetId)) {
            // Todo en la misma transacción: no puede quedar un bloqueo con follows, amistad o solicitudes vivas.
            // stopFollowing apunta en el outbox los follows y la amistad que se rompen.
            blockRepository.save(UserBlock.of(userId, targetId));
            outbox.blocked(userId, targetId);
            followGraph.stopFollowing(userId, targetId);
            followGraph.stopFollowing(targetId, userId);
            cancelPending(userId, targetId);
            cancelPending(targetId, userId);
            log.info("{} bloquea a {}", userId, targetId);
        }
    }

    @Override
    @Transactional
    public void unblock(SocialTargetCommand command) {
        // Si no estaba bloqueado no se apunta nada en el outbox
        if (blockRepository.delete(command.userId(), command.targetId())) {
            outbox.unblocked(command.userId(), command.targetId());
            log.info("{} desbloquea a {}", command.userId(), command.targetId());
        }
    }

    @Override
    public List<UUID> findBlocked(UUID userId) {
        return blockRepository.findBlockedIds(userId);
    }

    private void cancelPending(UUID senderId, UUID receiverId) {
        requestRepository.findPending(senderId, receiverId).ifPresent(request -> {
            request.cancel(Instant.now(clock));
            requestRepository.save(request);
        });
    }
}
