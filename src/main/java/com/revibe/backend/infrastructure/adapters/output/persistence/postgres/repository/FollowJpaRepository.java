package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowId;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface FollowJpaRepository extends JpaRepository<FollowEntity, FollowId> {

    long countByIdFollowedId(UUID followedId);

    long countByIdFollowerId(UUID followerId);

    /** Un DELETE directo; devuelve las filas borradas (0 o 1). */
    @Modifying
    @Transactional
    @Query("DELETE FROM FollowEntity f WHERE f.id = :id")
    int deleteByIdReturningCount(@Param("id")
    FollowId id);
}
