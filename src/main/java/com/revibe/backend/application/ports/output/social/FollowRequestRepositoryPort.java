package com.revibe.backend.application.ports.output.social;

import com.revibe.backend.domain.model.FollowRequest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FollowRequestRepositoryPort {

    /** Inserta (id null) o actualiza la solicitud. Si ya hay una pendiente en ese sentido lanza 409. */
    FollowRequest save(FollowRequest request);

    Optional<FollowRequest> findById(UUID id);

    /** La solicitud pendiente de {@code senderId} a {@code receiverId} (solo en ese sentido). */
    Optional<FollowRequest> findPending(UUID senderId, UUID receiverId);

    /** Pendientes que ha recibido {@code userId}, las más recientes primero. */
    List<FollowRequest> findPendingReceivedBy(UUID userId);

    /** Pendientes que ha enviado {@code userId}, las más recientes primero. */
    List<FollowRequest> findPendingSentBy(UUID userId);

    /**
     * Ids de quienes tienen una solicitud pendiente hacia {@code receiverId}. Solo los ids, sin cargar las solicitudes:
     * se usan para coger el candado de cada pareja antes de leerlas.
     */
    List<UUID> findPendingSenderIds(UUID receiverId);
}
