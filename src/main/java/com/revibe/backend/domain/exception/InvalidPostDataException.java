package com.revibe.backend.domain.exception;

/** Datos de una publicación que no cumplen las reglas (título, lugar, fotos, portada). 400. */
public class InvalidPostDataException extends RuntimeException {

    private final String field;

    public InvalidPostDataException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
