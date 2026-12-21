package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper;

import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowId;
import org.springframework.stereotype.Component;

@Component
public class FollowPersistenceMapper {

    public FollowEntity toEntity(Follow follow) {
        FollowEntity entity = new FollowEntity();
        entity.setId(new FollowId(follow.followerId(), follow.followedId()));
        entity.setCreatedAt(follow.createdAt());
        return entity;
    }

    public Follow toDomain(FollowEntity entity) {
        return new Follow(entity.getId().getFollowerId(), entity.getId().getFollowedId(), entity.getCreatedAt());
    }
}
