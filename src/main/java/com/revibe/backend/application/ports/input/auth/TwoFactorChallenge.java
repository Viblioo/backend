package com.revibe.backend.application.ports.input.auth;

import java.time.Duration;

/**
 * Contraseña correcta, falta el código 2FA.
 *
 * @param challengeToken
 *            se manda junto con el código a POST /auth/login/2fa; no es una sesión
 * @param expiresIn
 *            tiempo para mandar el código antes de tener que volver a hacer login
 */
public record TwoFactorChallenge(String challengeToken, Duration expiresIn) implements LoginOutcome {

    @Override
    public String toString() {
        return "TwoFactorChallenge[]";
    }
}
