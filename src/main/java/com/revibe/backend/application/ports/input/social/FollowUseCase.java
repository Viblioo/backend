package com.revibe.backend.application.ports.input.social;

import java.util.UUID;

public interface FollowUseCase {

    /**
     * {@code userId} quiere seguir a {@code targetId}. Cuenta pública: le sigue ya (y si el otro ya le seguía, pasan a
     * ser amigos). Cuenta privada: se crea una solicitud de seguimiento. 409 si ya le sigue o ya lo ha pedido.
     */
    FollowOutcome follow(SocialTargetCommand command);

    /** Deja de seguir a {@code targetId}; si eran amigos, dejan de serlo. 404 si no le seguía. */
    void unfollow(SocialTargetCommand command);

    /** Quita a {@code targetId} de tus seguidores; si eran amigos, dejan de serlo. 404 si no te seguía. */
    void removeFollower(SocialTargetCommand command);

    FollowStats stats(UUID userId);
}
