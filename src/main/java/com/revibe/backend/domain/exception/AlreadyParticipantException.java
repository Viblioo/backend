package com.revibe.backend.domain.exception;

/** El usuario ya está en el evento (aceptado o con solicitud pendiente). */
public class AlreadyParticipantException extends RuntimeException {

    public AlreadyParticipantException() {
        super("Ya participas en este evento");
    }
}
