package com.revibe.backend.application.ports.input.auth;

import java.util.List;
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
     * @return 10 códigos de respaldo en claro, para entrar si pierde el móvil. Se enseñan una sola vez
     *
     * @throws com.revibe.backend.domain.exception.InvalidTwoFactorStateException
     *             si ya está activada o no se ha hecho el setup
     * @throws com.revibe.backend.domain.exception.InvalidUserDataException
     *             si el código no es correcto
     * @throws com.revibe.backend.domain.exception.TooManyRequestsException
     *             si hay demasiados códigos incorrectos seguidos
     */
    List<String> enable(UUID userId, String code);

    /** Si está activa y cuántos códigos de respaldo quedan. */
    TwoFactorStatus status(UUID userId);

    /**
     * Desactiva la 2FA. Pide la contraseña y un código (de la app o de respaldo): con solo la sesión no se puede
     * quitar.
     *
     * @throws com.revibe.backend.domain.exception.InvalidTwoFactorStateException
     *             si no está activada
     * @throws com.revibe.backend.domain.exception.InvalidUserDataException
     *             contraseña (campo password) o código (campo code) incorrectos
     * @throws com.revibe.backend.domain.exception.TooManyRequestsException
     *             demasiados fallos seguidos
     */
    void disable(UUID userId, String password, String code);

    /**
     * Genera 10 códigos de respaldo nuevos; los anteriores dejan de valer. Pide un código de la app.
     *
     * @return los códigos en claro: se enseñan una sola vez
     */
    List<String> regenerateBackupCodes(UUID userId, String code);
}
