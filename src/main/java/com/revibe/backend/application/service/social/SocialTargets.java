package com.revibe.backend.application.service.social;

import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.UserStatus;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Comprobaciones comunes antes de crear una relación con otro usuario. */
@Component
@RequiredArgsConstructor
class SocialTargets {

    private final UserRepositoryPort userRepository;
    private final SocialGraphPort socialGraph;

    /** Que no sea uno mismo y que el otro exista (sin importar el estado). Para bloquear. */
    void requireOtherExisting(UUID userId, UUID targetId) {
        requireNotSelf(userId, targetId);
        if (userRepository.findById(targetId).isEmpty()) {
            throw new UserNotFoundException();
        }
    }

    /**
     * Que no sea uno mismo, que el otro esté ACTIVE y que no haya bloqueo en ningún sentido. Con bloqueo se responde
     * igual que si no existiera (404): no se revela quién te ha bloqueado.
     */
    void requireReachable(UUID userId, UUID targetId) {
        requireNotSelf(userId, targetId);
        boolean active = userRepository.findById(targetId)
                .map(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElse(false);
        if (!active || socialGraph.isBlockedEitherWay(userId, targetId)) {
            throw new UserNotFoundException();
        }
    }

    private static void requireNotSelf(UUID userId, UUID targetId) {
        if (userId.equals(targetId)) {
            throw new InvalidUserDataException("userId", "No puedes hacerlo contigo mismo");
        }
    }
}
