package com.revibe.backend.application.service.auth;

import com.revibe.backend.application.ports.input.auth.ActivateAccountUseCase;
import com.revibe.backend.application.ports.output.auth.ActivationCodePort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.InvalidActivationCodeException;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivateAccountService implements ActivateAccountUseCase {

    private final ActivationCodePort activationCodes;
    private final UserRepositoryPort userRepository;
    private final GraphOutboxPort outboxRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void activate(String code) {
        if (code == null || code.isBlank()) {
            throw new InvalidActivationCodeException();
        }

        var userId = activationCodes.find(code).orElseThrow(InvalidActivationCodeException::new);

        // Solo pasa de PENDING a ACTIVE: un usuario SUSPENDED o DELETED no se reactiva con un enlace viejo
        boolean activated = userRepository.activate(userId, Instant.now(clock));

        if (activated) {
            String payload = "{\"userId\":\"%s\"}".formatted(userId);
            outboxRepository.save(OutboxEvent.pending(OutboxEventType.USER_REGISTERED, payload));
            log.info("Cuenta {} activada", userId);
        } else if (!isActive(userId)) {
            // Ya activa (el escáner del correo abrió el enlace antes, o un segundo clic) es un éxito; lo demás no
            log.info("Enlace de activación de {} rechazado: la cuenta no está pendiente ni activa", userId);
            throw new InvalidActivationCodeException();
        }
    }

    private boolean isActive(UUID userId) {
        return userRepository.findById(userId).map(user -> user.getStatus() == UserStatus.ACTIVE).orElse(false);
    }
}
