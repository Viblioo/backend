package com.revibe.backend.application.ports.input.account;

import java.util.UUID;

/** Cambiar el email de la cuenta en dos pasos: pedir (código al email nuevo) y confirmar con el código. */
public interface EmailChangeUseCase {

    /**
     * Comprueba la contraseña y manda un código de 6 cifras a {@code newEmail}. Pedirlo otra vez sustituye el anterior.
     *
     * @throws com.revibe.backend.domain.exception.InvalidUserDataException
     *             contraseña incorrecta (password) o email no válido o igual al actual (email)
     * @throws com.revibe.backend.domain.exception.UserAlreadyExistsException
     *             el email ya es de otra cuenta (409)
     * @throws com.revibe.backend.domain.exception.TooManyRequestsException
     *             demasiados intentos o emails seguidos
     */
    void request(UUID userId, String newEmail, String password);

    /**
     * Cambia el email si el código es correcto y avisa a la dirección antigua.
     *
     * @return el email nuevo
     * @throws com.revibe.backend.domain.exception.InvalidUserDataException
     *             código incorrecto o caducado (code)
     */
    String confirm(UUID userId, String code);
}
