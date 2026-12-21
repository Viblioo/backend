package com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper;

import com.revibe.backend.domain.model.UserBlock;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.UserBlockEntity;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.UserBlockId;
import org.springframework.stereotype.Component;

@Component
public class UserBlockPersistenceMapper {

    public UserBlockEntity toEntity(UserBlock block) {
        UserBlockEntity entity = new UserBlockEntity();
        entity.setId(new UserBlockId(block.blockerId(), block.blockedId()));
        entity.setCreatedAt(block.createdAt());
        return entity;
    }

    public UserBlock toDomain(UserBlockEntity entity) {
        return new UserBlock(entity.getId().getBlockerId(), entity.getId().getBlockedId(), entity.getCreatedAt());
    }
}
