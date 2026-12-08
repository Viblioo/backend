package com.revibe.backend.domain.exception;

/** Datos de una liquidación que no cumplen las reglas (importe, a uno mismo, alguien que nunca participó). 400. */
public class InvalidSettlementException extends RuntimeException {

    private final String field;

    public InvalidSettlementException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
