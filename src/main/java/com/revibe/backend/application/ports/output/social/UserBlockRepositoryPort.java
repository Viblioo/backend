package com.revibe.backend.application.ports.output.social;

import com.revibe.backend.domain.model.UserBlock;
import java.util.List;
import java.util.UUID;

public interface UserBlockRepositoryPort {

    UserBlock save(UserBlock block);

    /** true si {@code blockerId} ha bloqueado a {@code blockedId} (solo en ese sentido). */
    boolean exists(UUID blockerId, UUID blockedId);

    /** false si no estaba bloqueado. */
    boolean delete(UUID blockerId, UUID blockedId);

    /** Usuarios que ha bloqueado {@code blockerId}. */
    List<UUID> findBlockedIds(UUID blockerId);
}
