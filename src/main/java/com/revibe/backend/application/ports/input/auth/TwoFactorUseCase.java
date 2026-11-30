package com.revibe.backend.application.ports.input.auth;

import java.util.UUID;

/**
 * Activar la 2FA por TOTP. Va en dos pasos para no activarla hasta saber que la app del usuario genera bien los
 * códigos.
 */
public interface TwoFactorUseCase {

    /**
     * Genera un secreto nuevo (sustituye a uno anterior sin activar) y lo devuelve para que el usuario lo añada a su
     * app.
     *
     * @throws com.revibe.backend.domain.exception.InvalidTwoFactorStateException
     *             si la 2FA ya está activada
     */
    TwoFactorSetup startSetup(UUID userId);

    /**
     * Activa la 2FA si el código coincide con el secreto del setup. Desde entonces el login pide el código.
     *
     * @throws com.revibe.backend.domain.exception.InvalidTwoFactorStateException
     *             si ya está activada o no se ha hecho el setup
     * @throws com.revibe.backend.domain.exception.InvalidUserDataException
     *             si el código no es correcto
     * @throws com.revibe.backend.domain.exception.TooManyRequestsException
     *             si hay demasiados códigos incorrectos seguidos
     */
    void enable(UUID userId, String code);
}
