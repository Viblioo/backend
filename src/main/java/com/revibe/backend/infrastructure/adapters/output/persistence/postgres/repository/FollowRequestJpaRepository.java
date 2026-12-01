package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.domain.model.FollowRequestStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowRequestEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FollowRequestJpaRepository extends JpaRepository<FollowRequestEntity, UUID> {

    Optional<FollowRequestEntity> findBySenderIdAndReceiverIdAndStatus(UUID senderId, UUID receiverId,
            FollowRequestStatus status);

    List<FollowRequestEntity> findByReceiverIdAndStatusOrderByCreatedAtDesc(UUID receiverId,
            FollowRequestStatus status);

    List<FollowRequestEntity> findBySenderIdAndStatusOrderByCreatedAtDesc(UUID senderId, FollowRequestStatus status);

    /** Proyección escalar: no mete las entidades en el contexto de persistencia. */
    @Query("SELECT r.senderId FROM FollowRequestEntity r WHERE r.receiverId = :receiverId AND r.status = :status")
    List<UUID> findSenderIdsByReceiverIdAndStatus(@Param("receiverId")
    UUID receiverId, @Param("status")
    FollowRequestStatus status);
}
