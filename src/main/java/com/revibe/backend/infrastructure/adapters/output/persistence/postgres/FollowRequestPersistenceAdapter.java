package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.social.FollowRequestRepositoryPort;
import com.revibe.backend.domain.exception.SocialRelationConflictException;
import com.revibe.backend.domain.model.FollowRequest;
import com.revibe.backend.domain.model.FollowRequestStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.mapper.FollowRequestPersistenceMapper;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.FollowRequestJpaRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FollowRequestPersistenceAdapter implements FollowRequestRepositoryPort {

    /** Índice único parcial de V10: una sola solicitud pendiente por (emisor, receptor). */
    private static final String UQ_PENDING = "uq_follow_request_pending";

    private final FollowRequestJpaRepository jpaRepository;
    private final FollowRequestPersistenceMapper mapper;

    @Override
    public FollowRequest save(FollowRequest request) {
        try {
            return mapper.toDomain(jpaRepository.saveAndFlush(mapper.toEntity(request)));
        } catch (DataIntegrityViolationException ex) {
            // Dos envíos simultáneos: los dos pasan el findPending y el segundo choca con el índice
            if (ex.getCause() instanceof ConstraintViolationException cve && cve.getConstraintName() != null
                    && cve.getConstraintName().toLowerCase(Locale.ROOT).contains(UQ_PENDING)) {
                throw SocialRelationConflictException.requestAlreadySent();
            }
            throw ex;
        }
    }

    @Override
    public Optional<FollowRequest> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<FollowRequest> findPending(UUID senderId, UUID receiverId) {
        return jpaRepository.findBySenderIdAndReceiverIdAndStatus(senderId, receiverId, FollowRequestStatus.PENDING)
                .map(mapper::toDomain);
    }

    @Override
    public List<FollowRequest> findPendingReceivedBy(UUID userId) {
        return jpaRepository.findByReceiverIdAndStatusOrderByCreatedAtDesc(userId, FollowRequestStatus.PENDING)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<FollowRequest> findPendingSentBy(UUID userId) {
        return jpaRepository.findBySenderIdAndStatusOrderByCreatedAtDesc(userId, FollowRequestStatus.PENDING)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<UUID> findPendingSenderIds(UUID receiverId) {
        return jpaRepository.findSenderIdsByReceiverIdAndStatus(receiverId, FollowRequestStatus.PENDING);
    }
}
