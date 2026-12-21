package com.revibe.backend.domain.exception;

/** La liquidación ya está confirmada: no se puede volver a confirmar ni cancelar. 409. */
public class SettlementNotPendingException extends RuntimeException {

    public SettlementNotPendingException() {
        super("El pago ya está confirmado");
    }
}
