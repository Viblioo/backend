package com.revibe.backend.application.service.auth;

import com.revibe.backend.application.ports.input.auth.CleanupPendingAccountsUseCase;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Una cuenta sin activar ocupa su email y su username: si nunca se activa (email ajeno, nombre reservado), pasado
 * revibe.activation.pending-account-ttl se borra y quedan libres. Una cuenta PENDING no ha podido iniciar sesión, así
 * que no tiene nada más que borrar (ni nodo en el grafo, que se crea al activar).
 */
@Slf4j
@Service
public class CleanupPendingAccountsService implements CleanupPendingAccountsUseCase {

    private final UserRepositoryPort userRepository;
    private final Clock clock;
    private final Duration pendingAccountTtl;

    public CleanupPendingAccountsService(UserRepositoryPort userRepository, Clock clock,
            @Value("${revibe.activation.pending-account-ttl:7d}")
            Duration pendingAccountTtl) {
        this.userRepository = userRepository;
        this.clock = clock;
        this.pendingAccountTtl = pendingAccountTtl;
    }

    @Override
    @Transactional
    public int cleanup() {
        int deleted = userRepository.deletePendingCreatedBefore(Instant.now(clock).minus(pendingAccountTtl));
        if (deleted > 0) {
            log.info("Borradas {} cuentas que nunca se activaron", deleted);
        }
        return deleted;
    }
}
