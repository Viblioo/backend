package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper;

import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.EventParticipantId;
import org.springframework.stereotype.Component;

@Component
public class EventParticipantPersistenceMapper {

    public EventParticipantEntity toEntity(EventParticipant participant) {
        EventParticipantEntity entity = new EventParticipantEntity();
        entity.setId(new EventParticipantId(participant.getEventId(), participant.getUserId()));
        entity.setRole(participant.getRole()); // enum → enum, el converter hace el resto
        entity.setStatus(participant.getStatus());
        entity.setInvitedBy(participant.getInvitedBy());
        entity.setLastReadMessageId(participant.getLastReadMessageId());
        entity.setChatMutedUntil(participant.getChatMutedUntil());
        entity.setCreatedAt(participant.getCreatedAt());
        entity.setUpdatedAt(participant.getUpdatedAt());
        return entity;
    }

    public EventParticipant toDomain(EventParticipantEntity entity) {
        return new EventParticipant(
                entity.getId().getEventId(),
                entity.getId().getUserId(),
                entity.getRole(),
                entity.getStatus(),
                entity.getInvitedBy(),
                entity.getLastReadMessageId(),
                entity.getChatMutedUntil(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
