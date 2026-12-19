package com.revibe.backend.application.service.account;

import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.domain.exception.InvalidUserDataException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.PasswordPolicy;
import com.revibe.backend.domain.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Pedir la contraseña antes de algo delicado (cambiar email, borrar la cuenta) con la sesión ya abierta: así una sesión
 * robada no basta. Comparte el límite de fallos con el cambio de contraseña.
 */
@Component
@RequiredArgsConstructor
public class PasswordConfirmation {

    private final PasswordHasherPort passwordHasher;
    private final RateLimiterPort rateLimiter;

    /** Lanza InvalidUserDataException (campo password) si no coincide, o 429 tras demasiados fallos. */
    public void check(User user, String password) {
        String key = user.getId().toString();
        rateLimiter.blockedFor(RateLimit.CHANGE_PASSWORD_FAILURES_PER_USER, key).ifPresent(wait -> {
            throw new TooManyRequestsException(wait);
        });
        if (password == null || PasswordPolicy.exceedsMaxBytes(password)
                || !passwordHasher.matches(password, user.getPasswordHash())) {
            rateLimiter.recordFailure(RateLimit.CHANGE_PASSWORD_FAILURES_PER_USER, key);
            // 400 y no 401: un 401 haría creer a la app que la sesión ha caducado
            throw new InvalidUserDataException("password", "La contraseña no es correcta");
        }
        rateLimiter.reset(RateLimit.CHANGE_PASSWORD_FAILURES_PER_USER, key);
    }
}
