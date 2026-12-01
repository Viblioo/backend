package com.revibe.backend.application.ports.input.social;

import com.revibe.backend.domain.model.FollowRequest;
import java.util.List;
import java.util.UUID;

/** Solicitudes para seguir a cuentas privadas. Se crean desde {@link FollowUseCase#follow}. */
public interface FollowRequestUseCase {

    /** Solo el receptor. Crea el follow y, si ya se seguían al revés, la amistad. */
    FollowRequest accept(RespondFollowRequestCommand command);

    /** Solo el receptor. */
    FollowRequest reject(RespondFollowRequestCommand command);

    /** Solo el emisor. */
    FollowRequest cancel(CancelFollowRequestCommand command);

    /**
     * Acepta todas las solicitudes pendientes que ha recibido el usuario. Al pasar la cuenta a pública: ya no hay nada
     * que aprobar y, si se quedasen pendientes, convivirían con follows directos.
     */
    void acceptAllReceived(UUID receiverId);

    /** Pendientes que ha recibido el usuario, las más recientes primero. */
    List<FollowRequest> findReceived(UUID userId);

    /** Pendientes que ha enviado el usuario, las más recientes primero. */
    List<FollowRequest> findSent(UUID userId);
}
