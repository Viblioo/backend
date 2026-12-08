package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantId;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventParticipantJpaRepository extends JpaRepository<EventParticipantEntity, EventParticipantId> {

    long countByIdEventIdAndStatus(UUID eventId, ParticipantStatus status);

    @Query("SELECT p.id.userId FROM EventParticipantEntity p WHERE p.id.eventId = :eventId AND p.status = :status")
    Set<UUID> findUserIdsByEventAndStatus(@Param("eventId")
    UUID eventId, @Param("status")
    ParticipantStatus status);

    boolean existsByIdEventIdAndIdUserIdAndStatusIn(UUID eventId, UUID userId, Collection<ParticipantStatus> statuses);

    /**
     * Solo la columna status. Al no devolver la entidad, Hibernate no la saca de la caché de primer nivel: cada llamada
     * va a la base de datos y ve el último estado confirmado (READ COMMITTED).
     */
    @Query("SELECT p.status FROM EventParticipantEntity p WHERE p.id = :id")
    Optional<ParticipantStatus> findStatusById(@Param("id")
    EventParticipantId id);

    /**
     * Mueve last_read_message_id solo si avanza. Nativa porque JPQL no compara UUID con "<"; PostgreSQL los compara
     * byte a byte, que con UUIDv7 es el orden de tiempo. clearAutomatically: si no, una lectura posterior en la misma
     * transacción sacaría la entidad de la caché con el valor antiguo. El trigger actualiza updated_at.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE event_participant
               SET last_read_message_id = :messageId
             WHERE event_id = :eventId AND user_id = :userId
               AND (last_read_message_id IS NULL OR last_read_message_id < :messageId)
            """, nativeQuery = true)
    int advanceLastRead(@Param("eventId")
    UUID eventId, @Param("userId")
    UUID userId, @Param("messageId")
    UUID messageId);
}
