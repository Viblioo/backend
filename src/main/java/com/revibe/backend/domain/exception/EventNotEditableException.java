package com.revibe.backend.domain.exception;

/** El evento existe y el usuario puede editarlo, pero su estado no lo permite. */
public class EventNotEditableException extends RuntimeException {

    public EventNotEditableException(String message) {
        super(message);
    }

    public static EventNotEditableException cancelled() {
        return new EventNotEditableException("El evento está cancelado y no se puede modificar");
    }

    public static EventNotEditableException finished() {
        return new EventNotEditableException("El evento ya ha terminado y no se puede modificar");
    }
}
