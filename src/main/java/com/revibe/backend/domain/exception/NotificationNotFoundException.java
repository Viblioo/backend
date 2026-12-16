package com.revibe.backend.domain.exception;

/** La notificación no existe o es de otro usuario (no se revela cuál de las dos). 404. */
public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException() {
        super("Notificación no encontrada");
    }
}
