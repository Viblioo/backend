package com.revibe.backend.domain.exception;

/** La sesión que se quiere cerrar no existe, ya ha caducado o no es del usuario. 404. */
public class SessionNotFoundException extends RuntimeException {

    public SessionNotFoundException() {
        super("Esa sesión ya no está abierta");
    }
}
