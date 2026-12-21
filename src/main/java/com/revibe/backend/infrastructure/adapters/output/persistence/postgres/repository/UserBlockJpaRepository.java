package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.UserBlockEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.UserBlockId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UserBlockJpaRepository extends JpaRepository<UserBlockEntity, UserBlockId> {

    @Query("SELECT b.id.blockedId FROM UserBlockEntity b WHERE b.id.blockerId = :blockerId")
    List<UUID> findBlockedIds(@Param("blockerId")
    UUID blockerId);

    /** Un DELETE directo; devuelve las filas borradas (0 o 1). */
    @Modifying
    @Transactional
    @Query("DELETE FROM UserBlockEntity b WHERE b.id = :id")
    int deleteByIdReturningCount(@Param("id")
    UserBlockId id);
}
