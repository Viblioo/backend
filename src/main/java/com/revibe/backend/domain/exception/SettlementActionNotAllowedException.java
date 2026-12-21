package com.revibe.backend.domain.exception;

/** El usuario no es la persona que puede hacer eso con la liquidación. Una factoría por acción. 403. */
public class SettlementActionNotAllowedException extends RuntimeException {

    private SettlementActionNotAllowedException(String message) {
        super(message);
    }

    public static SettlementActionNotAllowedException register() {
        return new SettlementActionNotAllowedException("Solo puedes registrar pagos que haces o que recibes");
    }

    public static SettlementActionNotAllowedException confirm() {
        return new SettlementActionNotAllowedException("Solo quien recibe el pago puede confirmarlo");
    }

    public static SettlementActionNotAllowedException cancel() {
        return new SettlementActionNotAllowedException("Solo quien paga o quien cobra puede cancelar el pago");
    }
}
