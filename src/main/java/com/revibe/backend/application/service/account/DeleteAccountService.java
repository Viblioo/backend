package com.revibe.backend.application.service.account;

import com.revibe.backend.application.ports.input.account.DeleteAccountUseCase;
import com.revibe.backend.application.ports.output.account.AccountDeletionPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.service.album.AfterCommit;
import com.revibe.backend.application.service.album.StoredFileRemover;
import com.revibe.backend.application.service.auth.TwoFactorCodeChecker;
import com.revibe.backend.application.service.user.MyProfiles;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.TwoFactor;
import com.revibe.backend.domain.model.User;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteAccountService implements DeleteAccountUseCase {

    private final MyProfiles myProfiles;
    private final PasswordConfirmation passwordConfirmation;
    private final TwoFactorRepositoryPort twoFactors;
    private final TwoFactorCodeChecker codeChecker;
    private final RateLimiterPort rateLimiter;
    private final AccountDeletionPort accountDeletion;
    private final GraphOutboxPort outbox;
    private final StoredFileRemover fileRemover;
    private final SessionPort sessions;
    private final Clock clock;

    @Override
    @Transactional
    public void delete(UUID userId, String password, @Nullable
    String code) {
        User user = myProfiles.requireForUpdate(userId);
        passwordConfirmation.check(user, password);
        checkTwoFactor(userId, code);

        List<String> files = accountDeletion.anonymize(userId, clock.instant());
        outbox.save(OutboxEvent.pending(OutboxEventType.USER_DELETED, "{\"userId\":\"%s\"}".formatted(userId)));

        // Las sesiones, dos veces: ahora, para que si Redis falla no quede la cuenta borrada con la sesión abierta; y tras
        // el commit, por si ha iniciado sesión justo antes de que se confirme
        sessions.revokeAll(userId);
        // Los ficheros, solo si la BD ha confirmado: si fallara el commit, la cuenta seguiría como estaba
        AfterCommit.run(() -> {
            files.forEach(fileRemover::removeNow);
            sessions.revokeAll(userId);
        });
        log.info("Cuenta {} borrada y anonimizada ({} ficheros por borrar)", userId, files.size());
    }

    private void checkTwoFactor(UUID userId, @Nullable
    String code) {
        Optional<TwoFactor> enabled = twoFactors.findByUserId(userId).filter(TwoFactor::isEnabled);
        if (enabled.isEmpty()) {
            return;
        }
        String key = userId.toString();
        rateLimiter.blockedFor(RateLimit.TWO_FACTOR_FAILURES_PER_USER, key).ifPresent(wait -> {
            throw new TooManyRequestsException(wait);
        });
        if (code == null || code.isBlank()
                || !codeChecker.matchesCodeOrBackup(userId, enabled.get().secret(), code.strip())) {
            rateLimiter.recordFailure(RateLimit.TWO_FACTOR_FAILURES_PER_USER, key);
            log.warn("Borrado de la cuenta {} rechazado: código 2FA incorrecto o ausente", userId);
            throw new InvalidUserDataException("code", "Hace falta el código de verificación en dos pasos");
        }
        rateLimiter.reset(RateLimit.TWO_FACTOR_FAILURES_PER_USER, key);
    }
}
