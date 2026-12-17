package com.revibe.backend.domain.exception;

/** Solo los moderadores ven y resuelven denuncias. 403. */
public class NotModeratorException extends RuntimeException {

    public NotModeratorException() {
        super("Solo los moderadores pueden hacer esto");
    }
}
