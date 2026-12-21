package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.ChatMessageEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Las consultas por cursor son nativas, como EventJpaRepository.findIdsAfter: el orden de UUID que importa es el de
 * PostgreSQL. Las tres usan el índice idx_event_message_event (event_id, id DESC).
 */
public interface ChatMessageJpaRepository extends JpaRepository<ChatMessageEntity, UUID> {

    /**
     * Inserta el mensaje salvo que ya exista otro del mismo remitente con el mismo client_message_id. Devuelve las
     * filas insertadas (0 o 1). Con ON CONFLICT el duplicado no da error, así que la transacción sigue viva. Los CAST
     * son para que PostgreSQL sepa el tipo cuando el valor es null.
     */
    @Modifying
    @Query(value = """
            INSERT INTO event_message (id, event_id, sender_id, type, body, payload, client_message_id, created_at)
            VALUES (:id, :eventId, CAST(:senderId AS uuid), :type, :body, CAST(:payload AS jsonb),
                    CAST(:clientMessageId AS uuid), :createdAt)
            ON CONFLICT (sender_id, client_message_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id")
    UUID id, @Param("eventId")
    UUID eventId, @Param("senderId")
    UUID senderId, @Param("type")
    String type, @Param("body")
    String body, @Param("payload")
    String payload, @Param("clientMessageId")
    UUID clientMessageId, @Param("createdAt")
    Instant createdAt);

    Optional<ChatMessageEntity> findBySenderIdAndClientMessageId(UUID senderId, UUID clientMessageId);

    Optional<ChatMessageEntity> findByIdAndEventId(UUID id, UUID eventId);

    @Query(value = """
            SELECT * FROM event_message
             WHERE event_id = :eventId
             ORDER BY id DESC
             LIMIT :limit
            """, nativeQuery = true)
    List<ChatMessageEntity> findLatest(@Param("eventId")
    UUID eventId, @Param("limit")
    int limit);

    @Query(value = """
            SELECT * FROM event_message
             WHERE event_id = :eventId AND id < :before
             ORDER BY id DESC
             LIMIT :limit
            """, nativeQuery = true)
    List<ChatMessageEntity> findBefore(@Param("eventId")
    UUID eventId, @Param("before")
    UUID before, @Param("limit")
    int limit);

    @Query(value = """
            SELECT * FROM event_message
             WHERE event_id = :eventId AND id > :after
             ORDER BY id ASC
             LIMIT :limit
            """, nativeQuery = true)
    List<ChatMessageEntity> findAfter(@Param("eventId")
    UUID eventId, @Param("after")
    UUID after, @Param("limit")
    int limit);
}
