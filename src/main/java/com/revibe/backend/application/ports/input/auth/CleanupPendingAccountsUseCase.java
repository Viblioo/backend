package com.revibe.backend.application.ports.input.auth;

/** Borra las cuentas que se registraron y nunca se activaron. Lo lanza un scheduler. */
public interface CleanupPendingAccountsUseCase {

    /** Devuelve cuántas ha borrado. */
    int cleanup();
}
