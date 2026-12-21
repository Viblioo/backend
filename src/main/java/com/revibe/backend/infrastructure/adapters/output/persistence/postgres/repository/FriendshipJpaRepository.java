package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FriendshipEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FriendshipId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface FriendshipJpaRepository extends JpaRepository<FriendshipEntity, FriendshipId> {

    /** El usuario puede estar en user_a o en user_b: se devuelve la otra columna. */
    @Query("""
            SELECT CASE WHEN f.id.userA = :userId THEN f.id.userB ELSE f.id.userA END
              FROM FriendshipEntity f
             WHERE f.id.userA = :userId OR f.id.userB = :userId
            """)
    List<UUID> findFriendIds(@Param("userId")
    UUID userId);

    /** Un DELETE directo; devuelve las filas borradas (0 o 1). */
    @Modifying
    @Transactional
    @Query("DELETE FROM FriendshipEntity f WHERE f.id = :id")
    int deleteByIdReturningCount(@Param("id")
    FriendshipId id);
}
