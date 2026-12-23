package com.revibe.backend.application.ports.input.post;

public interface GetUserPostsUseCase {

    /**
     * Las publicaciones de un usuario, de la más reciente a la más antigua. UserNotFoundException si no existe, no está
     * activo o hay un bloqueo entre los dos; PrivateProfileException si la cuenta es privada y quien mira no la sigue.
     */
    FeedPage get(GetUserPostsQuery query);
}
