package com.revibe.backend.application.ports.output.social;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lecturas de las listas de seguidores y seguidos. Solo usuarios ACTIVE y sin bloqueos (en ningún sentido) con
 * {@code viewerId}. Orden: follow más reciente primero; empate por id de usuario descendente.
 */
public interface FollowQueryPort {

    /** Quienes siguen a {@code userId}. */
    List<FollowEntry> findFollowers(UUID userId, UUID viewerId, @Nullable
    FollowCursor after, int limit);

    /** A quienes sigue {@code userId}. */
    List<FollowEntry> findFollowing(UUID userId, UUID viewerId, @Nullable
    FollowCursor after, int limit);
}
