package com.revibe.backend.application.service.auth;

import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;

/** Atajos para lanzar TooManyRequestsException desde los servicios. */
@Slf4j
final class RateLimits {

    private RateLimits() {
    }

    /** Cuenta la petición y lanza 429 si con ella se pasa del límite. */
    static void acquire(RateLimiterPort limiter, RateLimit limit, String key) {
        limiter.tryAcquire(limit, key).ifPresent(wait -> {
            throw blocked(limit, key, wait);
        });
    }

    /** Lanza 429 si ya se ha llegado al límite, sin contar esta petición. */
    static void checkNotBlocked(RateLimiterPort limiter, RateLimit limit, String key) {
        limiter.blockedFor(limit, key).ifPresent(wait -> {
            throw blocked(limit, key, wait);
        });
    }

    private static TooManyRequestsException blocked(RateLimit limit, String key, Duration wait) {
        // La clave solo si es una IP o un id: las de email llevan la dirección
        String who = limit.name().endsWith("_PER_IP") || limit.name().endsWith("_PER_USER") ? key : "-";
        log.warn("Límite {} alcanzado (clave {}), bloqueado {} s", limit, who, wait.toSeconds());
        return new TooManyRequestsException(wait);
    }
}
