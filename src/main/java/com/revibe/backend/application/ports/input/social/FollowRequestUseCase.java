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

    /** Pendientes que ha recibido el usuario, las más recientes primero. */
    List<FollowRequest> findReceived(UUID userId);

    /** Pendientes que ha enviado el usuario, las más recientes primero. */
    List<FollowRequest> findSent(UUID userId);
}
