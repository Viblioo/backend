package com.revibe.backend.domain.exception;

/** Datos de una foto que no cumplen las reglas (tipo, tamaño, medidas, blurHash, cuántas a la vez). 400. */
public class InvalidPhotoException extends RuntimeException {

    private final String field;

    public InvalidPhotoException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
