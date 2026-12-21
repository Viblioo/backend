package com.revibe.backend.application.service.auth;

import static com.revibe.backend.application.service.auth.RateLimits.checkNotBlocked;

import com.revibe.backend.application.ports.input.auth.TwoFactorSetup;
import com.revibe.backend.application.ports.input.auth.TwoFactorStatus;
import com.revibe.backend.application.ports.input.auth.TwoFactorUseCase;
import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.TotpPort;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.InvalidTwoFactorStateException;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.PasswordPolicy;
import com.revibe.backend.domain.model.TwoFactor;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwoFactorService implements TwoFactorUseCase {

    private final UserRepositoryPort users;
    private final TwoFactorRepositoryPort twoFactors;
    private final TotpPort totp;
    private final TwoFactorCodeChecker codeChecker;
    private final BackupCodes backupCodes;
    private final PasswordHasherPort passwordHasher;
    private final RateLimiterPort rateLimiter;
    private final Clock clock;

    @Override
    @Transactional
    public TwoFactorSetup startSetup(UUID userId) {
        var user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        if (twoFactors.findByUserId(userId).filter(TwoFactor::isEnabled).isPresent()) {
            // Cambiar el secreto de una 2FA activa sin pedir el código actual dejaría a quien robe la sesión quitarla
            throw InvalidTwoFactorStateException.alreadyEnabled();
        }

        String secret = totp.generateSecret();
        twoFactors.save(new TwoFactor(userId, secret, null));
        return new TwoFactorSetup(secret, totp.otpauthUri(secret, user.getEmail()));
    }

    @Override
    @Transactional
    public List<String> enable(UUID userId, String code) {
        // Antes de mirar nada: bloqueado no puede ni saber en qué estado está su 2FA
        checkNotBlocked(rateLimiter, RateLimit.TWO_FACTOR_FAILURES_PER_USER, userId.toString());
        var pending = twoFactors.findByUserId(userId).orElseThrow(InvalidTwoFactorStateException::setupNotStarted);
        if (pending.isEnabled()) {
            throw InvalidTwoFactorStateException.alreadyEnabled();
        }
        checkTotp(userId, pending.secret(), code, false);

        twoFactors.save(pending.enable(clock.instant()));
        log.info("2FA activada para {}", userId);
        return backupCodes.regenerate(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public TwoFactorStatus status(UUID userId) {
        boolean enabled = twoFactors.findByUserId(userId).filter(TwoFactor::isEnabled).isPresent();
        return new TwoFactorStatus(enabled, enabled ? backupCodes.remaining(userId) : 0);
    }

    @Override
    @Transactional
    public void disable(UUID userId, String password, String code) {
        var user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        var enabled = twoFactors.findByUserId(userId)
                .filter(TwoFactor::isEnabled)
                .orElseThrow(InvalidTwoFactorStateException::notEnabled);

        checkPassword(userId, user.getPasswordHash(), password);
        checkTotp(userId, enabled.secret(), code, true);

        twoFactors.delete(userId);
        backupCodes.deleteAll(userId);
        log.info("2FA desactivada para {}", userId);
    }

    @Override
    @Transactional
    public List<String> regenerateBackupCodes(UUID userId, String code) {
        var enabled = twoFactors.findByUserId(userId)
                .filter(TwoFactor::isEnabled)
                .orElseThrow(InvalidTwoFactorStateException::notEnabled);
        checkTotp(userId, enabled.secret(), code, false);
        log.info("Códigos de respaldo de la 2FA regenerados para {}", userId);
        return backupCodes.regenerate(userId);
    }

    private void checkPassword(UUID userId, String storedHash, String password) {
        String limitKey = userId.toString();
        // Con una sesión robada no se debe poder probar contraseñas sin límite
        checkNotBlocked(rateLimiter, RateLimit.CHANGE_PASSWORD_FAILURES_PER_USER, limitKey);
        if (PasswordPolicy.exceedsMaxBytes(password) || !passwordHasher.matches(password, storedHash)) {
            rateLimiter.recordFailure(RateLimit.CHANGE_PASSWORD_FAILURES_PER_USER, limitKey);
            log.warn("Contraseña incorrecta al gestionar la 2FA de {}", userId);
            throw new InvalidUserDataException("password", "La contraseña no es correcta");
        }
        rateLimiter.reset(RateLimit.CHANGE_PASSWORD_FAILURES_PER_USER, limitKey);
    }

    private void checkTotp(UUID userId, String secret, String code, boolean allowBackup) {
        String limitKey = userId.toString();
        checkNotBlocked(rateLimiter, RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);
        boolean ok = allowBackup
                ? codeChecker.matchesCodeOrBackup(userId, secret, code)
                : codeChecker.matches(userId, secret, code);
        if (!ok) {
            rateLimiter.recordFailure(RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);
            log.warn("Código 2FA incorrecto de {}", userId);
            // 400 y no 401: un 401 haría creer a la app que la sesión ha caducado
            throw new InvalidUserDataException("code", "El código no es correcto");
        }
        rateLimiter.reset(RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);
    }
}
