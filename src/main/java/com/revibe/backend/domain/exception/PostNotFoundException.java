package com.revibe.backend.domain.exception;

/** La publicación no existe, o quien pregunta no puede verla (no se revela cuál de las dos). 404. */
public class PostNotFoundException extends RuntimeException {

    public PostNotFoundException() {
        super("Publicación no encontrada");
    }
}
