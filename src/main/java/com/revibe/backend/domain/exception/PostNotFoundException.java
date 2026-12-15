package com.revibe.backend.domain.exception;

/** La publicación no existe. 404. */
public class PostNotFoundException extends RuntimeException {

    public PostNotFoundException() {
        super("Publicación no encontrada");
    }
}
