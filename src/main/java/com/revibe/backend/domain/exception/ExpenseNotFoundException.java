package com.revibe.backend.domain.exception;

/** El gasto no existe, está borrado o es de otro evento. 404. */
public class ExpenseNotFoundException extends RuntimeException {

    public ExpenseNotFoundException() {
        super("El gasto no existe");
    }
}
