package com.revibe.backend.domain.exception;

/** Un moderador no puede banear a otro ni a sí mismo. */
public class CannotBanModeratorException extends RuntimeException {

    public CannotBanModeratorException() {
        super("No se puede banear a un moderador");
    }
}
