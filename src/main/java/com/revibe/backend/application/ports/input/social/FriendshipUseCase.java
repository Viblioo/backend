package com.revibe.backend.application.ports.input.social;

import java.util.List;
import java.util.UUID;

/**
 * Amigos = usuarios que se siguen mutuamente. No se crean ni se rompen aquí: lo hace FollowUseCase al seguir / dejar de
 * seguir.
 */
public interface FriendshipUseCase {

    /** Ids de los amigos del usuario. */
    List<UUID> findFriends(UUID userId);
}
