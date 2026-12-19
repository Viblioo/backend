package com.revibe.backend.domain.exception;

/** La persona sobre la que se actúa no es participante aceptado del evento. */
public class ParticipantNotFoundException extends RuntimeException {

    public ParticipantNotFoundException() {
        super("Esa persona no participa en este evento");
    }
}
