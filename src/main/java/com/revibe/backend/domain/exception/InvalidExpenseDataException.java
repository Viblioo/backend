package com.revibe.backend.domain.exception;

/** Datos de un gasto o de su reparto que no cumplen las reglas. Mismo formato que InvalidEventDataException. 400. */
public class InvalidExpenseDataException extends RuntimeException {

    private final String field;

    public InvalidExpenseDataException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
