package com.revibe.backend.application.ports.input.social;

public interface FollowUseCase {

    /**
     * {@code userId} quiere seguir a {@code targetId}. Cuenta pública: le sigue ya (y si el otro ya le seguía, pasan a
     * ser amigos); si quedaba una solicitud pendiente de cuando era privada, se acepta. Cuenta privada: se crea una
     * solicitud de seguimiento, 409 si ya la había. 409 si ya le sigue.
     */
    FollowOutcome follow(SocialTargetCommand command);

    /** Deja de seguir a {@code targetId}; si eran amigos, dejan de serlo. 404 si no le seguía. */
    void unfollow(SocialTargetCommand command);

    /** Quita a {@code targetId} de tus seguidores; si eran amigos, dejan de serlo. 404 si no te seguía. */
    void removeFollower(SocialTargetCommand command);

    /**
     * Seguidores y seguidos de {@code targetId}, visto por {@code userId}. Los propios siempre; los de otro, 404 si no
     * existe, no está activo o hay un bloqueo en algún sentido.
     */
    FollowStats stats(SocialTargetCommand command);
}
