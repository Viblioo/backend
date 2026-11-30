package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.auth.TwoFactorChallenge;
import io.swagger.v3.oas.annotations.media.Schema;

/** Respuesta 202 de POST /api/v1/auth/login cuando el usuario tiene la 2FA activada. */
public record TwoFactorChallengeResponse(

        @Schema(description = "Siempre true: falta el código de la app de autenticación", example = "true")
        boolean twoFactorRequired,

        @Schema(description = "Mandarlo con el código a POST /api/v1/auth/login/2fa. No es un token de sesión")
        String challengeToken,

        @Schema(description = "Segundos para mandar el código; después hay que volver a hacer login", example = "300")
        long expiresIn) {

    public static TwoFactorChallengeResponse from(TwoFactorChallenge challenge) {
        return new TwoFactorChallengeResponse(true, challenge.challengeToken(), challenge.expiresIn().toSeconds());
    }

    @Override
    public String toString() {
        return "TwoFactorChallengeResponse[]";
    }
}
