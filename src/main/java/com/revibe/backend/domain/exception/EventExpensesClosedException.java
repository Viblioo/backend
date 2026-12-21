package com.revibe.backend.domain.exception;

/** El evento está cancelado: los gastos se pueden ver y saldar, pero no crear, editar ni borrar. 409. */
public class EventExpensesClosedException extends RuntimeException {

    public EventExpensesClosedException() {
        super("El plan está cancelado: ya no se pueden modificar los gastos");
    }
}
