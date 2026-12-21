package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.domain.model.UserStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.UserEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserJpaRepository extends JpaRepository<UserEntity, UUID> {

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    Optional<UserEntity> findByUsername(String username);

    Optional<UserEntity> findByEmail(String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserEntity u set u.passwordHash = :hash where u.id = :id")
    int updatePasswordHash(@Param("id")
    UUID id, @Param("hash")
    String passwordHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update UserEntity u
               set u.status = :to, u.emailVerifiedAt = :verifiedAt
             where u.id = :id and u.status = :from
            """)
    int updateStatus(@Param("id")
    UUID id,
            @Param("from")
            UserStatus from,
            @Param("to")
            UserStatus to,
            @Param("verifiedAt")
            Instant verifiedAt);

    /** Nativa: el orden de UUID que importa es el de PostgreSQL, que es el que usa el "id > :after". */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM users WHERE status = 'pending' AND created_at < :cutoff", nativeQuery = true)
    int deletePendingCreatedBefore(@Param("cutoff")
    Instant cutoff);

    @Query(value = """
            SELECT id FROM users
             WHERE status = 'active' AND id > :after
             ORDER BY id
             LIMIT :limit
            """, nativeQuery = true)
    List<UUID> findActiveIdsAfter(@Param("after")
    UUID after, @Param("limit")
    int limit);

    @Query("select u.isPrivate from UserEntity u where u.id = :id")
    Optional<Boolean> findIsPrivateById(@Param("id")
    UUID id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserEntity u set u.isPrivate = :isPrivate where u.id = :id")
    int updateIsPrivate(@Param("id")
    UUID id, @Param("isPrivate")
    boolean isPrivate);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserEntity u set u.firstName = :firstName, u.lastName = :lastName, u.bio = :bio where u.id = :id")
    int updateProfile(@Param("id")
    UUID id, @Param("firstName")
    String firstName, @Param("lastName")
    String lastName, @Param("bio")
    String bio);

    /** Nativa: así la UNIQUE de username salta aquí con su nombre (users_username_key) y se puede traducir a 409. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE users SET username = :username, username_changed_at = :changedAt WHERE id = :id", nativeQuery = true)
    int updateUsername(@Param("id")
    UUID id, @Param("username")
    String username, @Param("changedAt")
    Instant changedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserEntity u set u.avatarKey = :avatarKey where u.id = :id")
    int updateAvatarKey(@Param("id")
    UUID id, @Param("avatarKey")
    String avatarKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserEntity u where u.id = :id")
    Optional<UserEntity> findByIdForUpdate(@Param("id")
    UUID id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE users SET email = :email, email_verified_at = :verifiedAt WHERE id = :id", nativeQuery = true)
    int updateEmail(@Param("id")
    UUID id, @Param("email")
    String email, @Param("verifiedAt")
    Instant verifiedAt);
}
