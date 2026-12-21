package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.domain.model.Friendship;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Apunta en graph_outbox los cambios sociales para que se repliquen en Neo4j. Se llama dentro de la transacción del
 * cambio: o se guardan los dos o ninguno.
 */
@Component
@RequiredArgsConstructor
class SocialOutbox {

    private final GraphOutboxPort outbox;

    void followAdded(UUID followerId, UUID followedId) {
        follow(OutboxEventType.FOLLOW_ADDED, followerId, followedId);
    }

    void followRemoved(UUID followerId, UUID followedId) {
        follow(OutboxEventType.FOLLOW_REMOVED, followerId, followedId);
    }

    void friendAdded(UUID a, UUID b) {
        friendship(OutboxEventType.FRIEND_ADDED, a, b);
    }

    void friendRemoved(UUID a, UUID b) {
        friendship(OutboxEventType.FRIEND_REMOVED, a, b);
    }

    void blocked(UUID blockerId, UUID blockedId) {
        block(OutboxEventType.USER_BLOCKED, blockerId, blockedId);
    }

    void unblocked(UUID blockerId, UUID blockedId) {
        block(OutboxEventType.USER_UNBLOCKED, blockerId, blockedId);
    }

    private void follow(OutboxEventType type, UUID followerId, UUID followedId) {
        save(type, "{\"followerId\":\"%s\",\"followedId\":\"%s\"}".formatted(followerId, followedId));
    }

    /** Ordenados como en la tabla friendship, para que el mismo par genere siempre el mismo payload. */
    private void friendship(OutboxEventType type, UUID a, UUID b) {
        Friendship ordered = Friendship.between(a, b);
        save(type, "{\"userA\":\"%s\",\"userB\":\"%s\"}".formatted(ordered.userA(), ordered.userB()));
    }

    private void block(OutboxEventType type, UUID blockerId, UUID blockedId) {
        save(type, "{\"blockerId\":\"%s\",\"blockedId\":\"%s\"}".formatted(blockerId, blockedId));
    }

    private void save(OutboxEventType type, String payload) {
        outbox.save(OutboxEvent.pending(type, payload));
    }
}
