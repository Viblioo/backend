package com.revibe.backend.domain.exception;

/** Solo quien creó la publicación puede editarla o borrarla. 403. */
public class NotPostAuthorException extends RuntimeException {

    public NotPostAuthorException() {
        super("Solo el autor puede cambiar esta publicación");
    }
}
