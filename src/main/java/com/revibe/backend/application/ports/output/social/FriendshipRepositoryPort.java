package com.revibe.backend.application.ports.output.social;

import com.revibe.backend.domain.model.Friendship;
import java.util.List;
import java.util.UUID;

public interface FriendshipRepositoryPort {

    Friendship save(Friendship friendship);

    /** true si son amigos (el orden no importa). */
    boolean exists(UUID a, UUID b);

    /** Borra la amistad (el orden no importa). false si no existía. */
    boolean delete(UUID a, UUID b);

    /** Ids de los amigos de {@code userId}. */
    List<UUID> findFriendIds(UUID userId);
}
