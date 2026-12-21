package com.revibe.backend.domain.exception;

/** Solo quien creó el gasto, quien lo pagó o un organizador pueden editarlo o borrarlo. 403. */
public class ExpenseNotEditableException extends RuntimeException {

    public ExpenseNotEditableException() {
        super("Solo quien creó o pagó el gasto, o un organizador, puede modificarlo");
    }
}
