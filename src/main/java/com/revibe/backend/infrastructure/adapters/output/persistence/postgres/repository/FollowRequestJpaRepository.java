package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.domain.model.FollowRequestStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowRequestEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FollowRequestJpaRepository extends JpaRepository<FollowRequestEntity, UUID> {

    Optional<FollowRequestEntity> findBySenderIdAndReceiverIdAndStatus(UUID senderId, UUID receiverId,
            FollowRequestStatus status);

    List<FollowRequestEntity> findByReceiverIdAndStatusOrderByCreatedAtDesc(UUID receiverId,
            FollowRequestStatus status);

    List<FollowRequestEntity> findBySenderIdAndStatusOrderByCreatedAtDesc(UUID senderId, FollowRequestStatus status);
}
