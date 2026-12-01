package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.domain.model.UserBlock;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.UserBlockId;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper.UserBlockPersistenceMapper;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.UserBlockJpaRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserBlockPersistenceAdapter implements UserBlockRepositoryPort {

    private final UserBlockJpaRepository jpaRepository;
    private final UserBlockPersistenceMapper mapper;

    @Override
    public UserBlock save(UserBlock block) {
        return mapper.toDomain(jpaRepository.saveAndFlush(mapper.toEntity(block)));
    }

    @Override
    public boolean exists(UUID blockerId, UUID blockedId) {
        return jpaRepository.existsById(new UserBlockId(blockerId, blockedId));
    }

    @Override
    public boolean delete(UUID blockerId, UUID blockedId) {
        return jpaRepository.deleteByIdReturningCount(new UserBlockId(blockerId, blockedId)) > 0;
    }

    @Override
    public List<UUID> findBlockedIds(UUID blockerId) {
        return jpaRepository.findBlockedIds(blockerId);
    }
}
