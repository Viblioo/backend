package com.revibe.backend.application.ports.input.auth;

public interface LoginUseCase {

    /**
     * Comprueba usuario (username o email) y contraseña. Si el usuario no tiene 2FA abre una sesión
     * ({@link LoginResult}); si la tiene, devuelve una verificación pendiente del código ({@link TwoFactorChallenge}).
     *
     * @throws com.revibe.backend.domain.exception.InvalidCredentialsException
     *             si el usuario no existe o la contraseña no coincide
     * @throws com.revibe.backend.domain.exception.AccountNotActiveException
     *             si las credenciales son correctas pero la cuenta está PENDING o SUSPENDED
     * @throws com.revibe.backend.domain.exception.TooManyRequestsException
     *             si la cuenta o la IP han superado el límite de intentos fallidos
     */
    LoginOutcome login(LoginCommand command);

    /**
     * Segundo paso del login con 2FA: comprueba el código de la app y abre la sesión.
     *
     * @throws com.revibe.backend.domain.exception.InvalidTwoFactorCodeException
     *             si el código no es correcto o la verificación ha caducado o no existe
     * @throws com.revibe.backend.domain.exception.TooManyRequestsException
     *             si el usuario o la IP han superado el límite de intentos fallidos
     */
    LoginResult loginWithTwoFactor(TwoFactorLoginCommand command);
}
