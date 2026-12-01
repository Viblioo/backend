package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventParticipantJpaRepository extends JpaRepository<EventParticipantEntity, EventParticipantId> {

    long countByIdEventIdAndStatus(UUID eventId, ParticipantStatus status);

    /**
     * Solo la columna status. Al no devolver la entidad, Hibernate no la saca de la caché de primer nivel: cada
     * llamada va a la base de datos y ve el último estado confirmado (READ COMMITTED).
     */
    @Query("SELECT p.status FROM EventParticipantEntity p WHERE p.id = :id")
    Optional<ParticipantStatus> findStatusById(@Param("id")
    EventParticipantId id);
}
