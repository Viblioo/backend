package com.revibe.backend.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * 2FA por TOTP (app de autenticación) de un usuario. Mientras {@code enabledAt} es null la configuración está a medias:
 * hay secreto pero el usuario aún no ha demostrado que su app genera códigos válidos, así que el login no lo pide.
 *
 * @param secret
 *            secreto TOTP en Base32, en claro (el adaptador de persistencia lo cifra)
 */
public record TwoFactor(UUID userId, String secret, Instant enabledAt) {

    public boolean isEnabled() {
        return enabledAt != null;
    }

    public TwoFactor enable(Instant at) {
        return new TwoFactor(userId, secret, at);
    }

    // Que el secreto no acabe en los logs
    @Override
    public String toString() {
        return "TwoFactor[userId=%s, enabledAt=%s]".formatted(userId, enabledAt);
    }
}
