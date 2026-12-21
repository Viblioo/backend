package com.revibe.backend.domain.exception;

/** El usuario ve el evento pero no lo organiza (owner/admin), así que no puede modificarlo. */
public class NotEventOrganizerException extends RuntimeException {

    public NotEventOrganizerException() {
        super("Solo el organizador puede modificar este evento");
    }
}
