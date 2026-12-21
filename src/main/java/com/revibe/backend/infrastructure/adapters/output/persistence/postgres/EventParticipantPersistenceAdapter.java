package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantId;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper.EventParticipantPersistenceMapper;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.EventParticipantJpaRepository;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EventParticipantPersistenceAdapter implements EventParticipantRepositoryPort {

    private final EventParticipantJpaRepository jpaRepository;
    private final EventParticipantPersistenceMapper mapper;

    @Override
    public Optional<EventParticipant> findByEventAndUser(UUID eventId, UUID userId) {
        return jpaRepository.findById(new EventParticipantId(eventId, userId)).map(mapper::toDomain);
    }

    @Override
    public Optional<ParticipantStatus> findStatus(UUID eventId, UUID userId) {
        return jpaRepository.findStatusById(new EventParticipantId(eventId, userId));
    }

    @Override
    public EventParticipant save(EventParticipant participant) {
        return mapper.toDomain(jpaRepository.saveAndFlush(mapper.toEntity(participant)));
    }

    @Override
    public long countAccepted(UUID eventId) {
        return jpaRepository.countByIdEventIdAndStatus(eventId, ParticipantStatus.ACCEPTED);
    }

    @Override
    public boolean advanceLastRead(UUID eventId, UUID userId, UUID messageId) {
        return jpaRepository.advanceLastRead(eventId, userId, messageId) > 0;
    }

    @Override
    public long countByStatus(UUID eventId, ParticipantStatus status) {
        return jpaRepository.countByIdEventIdAndStatus(eventId, status);
    }

    @Override
    public Set<UUID> findAcceptedUserIds(UUID eventId) {
        return jpaRepository.findUserIdsByEventAndStatus(eventId, ParticipantStatus.ACCEPTED);
    }

    @Override
    public boolean hasBeenMember(UUID eventId, UUID userId) {
        return jpaRepository.existsByIdEventIdAndIdUserIdAndStatusIn(eventId, userId,
                EnumSet.of(ParticipantStatus.ACCEPTED, ParticipantStatus.LEFT, ParticipantStatus.REMOVED));
    }
}
