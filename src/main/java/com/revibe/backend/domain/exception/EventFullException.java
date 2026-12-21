package com.revibe.backend.domain.exception;

/** El evento ya tiene tantos participantes aceptados como su maxParticipants. */
public class EventFullException extends RuntimeException {

    public EventFullException() {
        super("El evento está completo");
    }
}
