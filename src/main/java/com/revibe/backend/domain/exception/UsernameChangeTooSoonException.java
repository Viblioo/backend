package com.revibe.backend.domain.exception;

import java.time.Instant;
import lombok.Getter;

/** Ha cambiado el username hace menos de 14 días. 409 con la fecha en la que podrá volver a cambiarlo. */
@Getter
public class UsernameChangeTooSoonException extends RuntimeException {

    private final Instant nextChangeAt;

    public UsernameChangeTooSoonException(Instant nextChangeAt) {
        super("Ya has cambiado tu nombre de usuario hace poco");
        this.nextChangeAt = nextChangeAt;
    }
}
