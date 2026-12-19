package com.revibe.backend.domain.exception;

/** La operación de 2FA no encaja con su estado actual (ya activada, o activar sin haber hecho el setup). */
public class InvalidTwoFactorStateException extends RuntimeException {

    public InvalidTwoFactorStateException(String message) {
        super(message);
    }

    public static InvalidTwoFactorStateException alreadyEnabled() {
        return new InvalidTwoFactorStateException("La verificación en dos pasos ya está activada");
    }

    public static InvalidTwoFactorStateException setupNotStarted() {
        return new InvalidTwoFactorStateException("Primero hay que generar el secreto (POST /users/me/2fa/setup)");
    }

    public static InvalidTwoFactorStateException notEnabled() {
        return new InvalidTwoFactorStateException("La verificación en dos pasos no está activada");
    }
}
