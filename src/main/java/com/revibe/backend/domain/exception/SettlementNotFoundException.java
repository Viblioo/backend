package com.revibe.backend.domain.exception;

/** La liquidación no existe o es de otro evento. 404. */
public class SettlementNotFoundException extends RuntimeException {

    public SettlementNotFoundException() {
        super("La liquidación no existe");
    }
}
