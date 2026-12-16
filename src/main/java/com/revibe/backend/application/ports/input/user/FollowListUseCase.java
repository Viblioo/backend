package com.revibe.backend.application.ports.input.user;

/**
 * Listas de seguidores y seguidos, de la relación más reciente a la más antigua. Nunca sale nadie con un bloqueo con
 * quien mira. En una cuenta privada solo las ven ella misma y quien la sigue.
 */
public interface FollowListUseCase {

    int DEFAULT_LIMIT = 30;
    int MAX_LIMIT = 100;

    /**
     * @throws com.revibe.backend.domain.exception.UserNotFoundException
     *             no existe, no está activo o ha bloqueado a quien mira (404)
     * @throws com.revibe.backend.domain.exception.PrivateProfileException
     *             cuenta privada que no sigue (403)
     */
    FollowListPage followers(FollowListQuery query);

    /** Igual que {@link #followers} pero las cuentas a las que sigue. */
    FollowListPage following(FollowListQuery query);
}
