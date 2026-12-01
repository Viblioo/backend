package com.revibe.backend.domain.exception;

/** El usuario no está en el evento (o ya había salido). */
public class NotParticipantException extends RuntimeException {

    public NotParticipantException() {
        super("No participas en este evento");
    }
}
