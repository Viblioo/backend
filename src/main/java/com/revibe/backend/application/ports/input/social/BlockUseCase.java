package com.revibe.backend.application.ports.input.social;

import java.util.List;
import java.util.UUID;

public interface BlockUseCase {

    /**
     * Bloquea a {@code targetId}: rompe la amistad, los follows en los dos sentidos y cancela la solicitud pendiente.
     * Idempotente: bloquear a alguien ya bloqueado no hace nada.
     */
    void block(SocialTargetCommand command);

    /** Idempotente: desbloquear a alguien no bloqueado no hace nada. No restaura lo que rompió el bloqueo. */
    void unblock(SocialTargetCommand command);

    /** Ids de los usuarios que ha bloqueado. */
    List<UUID> findBlocked(UUID userId);
}
