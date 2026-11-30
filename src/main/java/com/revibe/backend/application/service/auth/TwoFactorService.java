package com.revibe.backend.application.service.auth;

import static com.revibe.backend.application.service.auth.RateLimits.checkNotBlocked;

import com.revibe.backend.application.ports.input.auth.TwoFactorSetup;
import com.revibe.backend.application.ports.input.auth.TwoFactorUseCase;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.TotpPort;
import com.revibe.backend.application.ports.output.security.TwoFactorRepositoryPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.exception.InvalidTwoFactorStateException;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.TwoFactor;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TwoFactorService implements TwoFactorUseCase {

    private final UserRepositoryPort users;
    private final TwoFactorRepositoryPort twoFactors;
    private final TotpPort totp;
    private final TwoFactorCodeChecker codeChecker;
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
    public void enable(UUID userId, String code) {
        String limitKey = userId.toString();
        checkNotBlocked(rateLimiter, RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);

        var pending = twoFactors.findByUserId(userId).orElseThrow(InvalidTwoFactorStateException::setupNotStarted);
        if (pending.isEnabled()) {
            throw InvalidTwoFactorStateException.alreadyEnabled();
        }

        if (!codeChecker.matches(userId, pending.secret(), code)) {
            rateLimiter.recordFailure(RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);
            // 400 y no 401: un 401 haría creer a la app que la sesión ha caducado
            throw new InvalidUserDataException("code", "El código no es correcto");
        }
        rateLimiter.reset(RateLimit.TWO_FACTOR_FAILURES_PER_USER, limitKey);

        twoFactors.save(pending.enable(clock.instant()));
    }
}
