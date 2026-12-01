package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper;

import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowRequestEntity;
import org.springframework.stereotype.Component;

@Component
public class FollowRequestPersistenceMapper {

    public FollowRequestEntity toEntity(FollowRequest request) {
        FollowRequestEntity entity = new FollowRequestEntity();
        entity.setId(request.getId());
        entity.setSenderId(request.getSenderId());
        entity.setReceiverId(request.getReceiverId());
        entity.setStatus(request.getStatus());
        entity.setCreatedAt(request.getCreatedAt());
        entity.setRespondedAt(request.getRespondedAt());
        return entity;
    }

    public FollowRequest toDomain(FollowRequestEntity entity) {
        return new FollowRequest(
                entity.getId(),
                entity.getSenderId(),
                entity.getReceiverId(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getRespondedAt());
    }
}
