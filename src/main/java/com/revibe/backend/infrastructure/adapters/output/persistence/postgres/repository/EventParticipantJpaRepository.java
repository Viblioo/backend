package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository;

import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantId;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventParticipantJpaRepository extends JpaRepository<EventParticipantEntity, EventParticipantId> {

    long countByIdEventIdAndStatus(UUID eventId, ParticipantStatus status);
}
