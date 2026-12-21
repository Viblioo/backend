package com.revibe.backend.domain.exception;

/**
 * Segundo paso del login: código 2FA incorrecto, o verificación caducada o inexistente. Mismo mensaje en todos los
 * casos.
 */
public class InvalidTwoFactorCodeException extends RuntimeException {

    public InvalidTwoFactorCodeException() {
        super("El código no es válido o la verificación ha caducado");
    }
}
