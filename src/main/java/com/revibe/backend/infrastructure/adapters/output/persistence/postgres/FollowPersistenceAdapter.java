package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FollowId;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper.FollowPersistenceMapper;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.FollowJpaRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FollowPersistenceAdapter implements FollowRepositoryPort {

    private final FollowJpaRepository jpaRepository;
    private final FollowPersistenceMapper mapper;

    @Override
    public Follow save(Follow follow) {
        return mapper.toDomain(jpaRepository.saveAndFlush(mapper.toEntity(follow)));
    }

    @Override
    public boolean exists(UUID followerId, UUID followedId) {
        return jpaRepository.existsById(new FollowId(followerId, followedId));
    }

    @Override
    public boolean delete(UUID followerId, UUID followedId) {
        return jpaRepository.deleteByIdReturningCount(new FollowId(followerId, followedId)) > 0;
    }

    @Override
    public long countFollowers(UUID userId) {
        return jpaRepository.countByIdFollowedId(userId);
    }

    @Override
    public long countFollowing(UUID userId) {
        return jpaRepository.countByIdFollowerId(userId);
    }
}
