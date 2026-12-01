package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.domain.model.Friendship;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Único sitio que crea o borra follows. friendship es el seguimiento mutuo guardado aparte (lo leen otros módulos, p.
 * ej. eventos FRIENDS): aquí se mantiene a la par en la misma transacción que el follow.
 */
@Component
@RequiredArgsConstructor
class FollowGraph {

    private final FollowRepositoryPort followRepository;
    private final FriendshipRepositoryPort friendshipRepository;

    /** followerId pasa a seguir a followedId. Si el otro ya le seguía, pasan a ser amigos. */
    void startFollowing(UUID followerId, UUID followedId) {
        if (!followRepository.exists(followerId, followedId)) {
            followRepository.save(Follow.of(followerId, followedId));
        }
        if (followRepository.exists(followedId, followerId) && !friendshipRepository.exists(followerId, followedId)) {
            friendshipRepository.save(Friendship.between(followerId, followedId));
        }
    }

    /** followerId deja de seguir a followedId; si eran amigos, dejan de serlo. false si no le seguía. */
    boolean stopFollowing(UUID followerId, UUID followedId) {
        if (!followRepository.delete(followerId, followedId)) {
            return false;
        }
        friendshipRepository.delete(followerId, followedId);
        return true;
    }
}
