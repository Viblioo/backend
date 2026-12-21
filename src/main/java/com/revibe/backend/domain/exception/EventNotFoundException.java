package com.revibe.backend.domain.exception;

/** El evento no existe o el usuario no puede verlo (no distinguimos para no revelar que existe). */
public class EventNotFoundException extends RuntimeException {

    public EventNotFoundException() {
        super("Evento no encontrado");
    }
}
