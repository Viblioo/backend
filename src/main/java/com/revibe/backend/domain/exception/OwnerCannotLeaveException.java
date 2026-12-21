package com.revibe.backend.domain.exception;

/** El organizador no puede salir: tiene que cancelar el evento. */
public class OwnerCannotLeaveException extends RuntimeException {

    public OwnerCannotLeaveException() {
        super("El organizador no puede salir de su propio evento");
    }
}
