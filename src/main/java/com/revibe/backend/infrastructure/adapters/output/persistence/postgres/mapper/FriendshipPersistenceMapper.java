package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper;

import com.revibe.backend.domain.model.Friendship;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FriendshipEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FriendshipId;
import org.springframework.stereotype.Component;

@Component
public class FriendshipPersistenceMapper {

    public FriendshipEntity toEntity(Friendship friendship) {
        FriendshipEntity entity = new FriendshipEntity();
        entity.setId(new FriendshipId(friendship.userA(), friendship.userB()));
        entity.setCreatedAt(friendship.createdAt());
        return entity;
    }

    public Friendship toDomain(FriendshipEntity entity) {
        return new Friendship(entity.getId().getUserA(), entity.getId().getUserB(), entity.getCreatedAt());
    }
}
