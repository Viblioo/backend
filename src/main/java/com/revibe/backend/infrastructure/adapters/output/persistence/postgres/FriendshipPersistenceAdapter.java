package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.domain.model.Friendship;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.entity.FriendshipId;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper.FriendshipPersistenceMapper;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.FriendshipJpaRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FriendshipPersistenceAdapter implements FriendshipRepositoryPort {

    private final FriendshipJpaRepository jpaRepository;
    private final FriendshipPersistenceMapper mapper;

    @Override
    public Friendship save(Friendship friendship) {
        // Se vuelve a ordenar por si alguien construyó el record a mano sin between(): el CHECK lo exige
        Friendship ordered = Friendship.between(friendship.userA(), friendship.userB());
        return mapper.toDomain(jpaRepository.saveAndFlush(mapper.toEntity(ordered)));
    }

    @Override
    public boolean exists(UUID a, UUID b) {
        return jpaRepository.existsById(idOf(a, b));
    }

    @Override
    public boolean delete(UUID a, UUID b) {
        return jpaRepository.deleteByIdReturningCount(idOf(a, b)) > 0;
    }

    @Override
    public List<UUID> findFriendIds(UUID userId) {
        return jpaRepository.findFriendIds(userId);
    }

    private static FriendshipId idOf(UUID a, UUID b) {
        Friendship ordered = Friendship.between(a, b);
        return new FriendshipId(ordered.userA(), ordered.userB());
    }
}
