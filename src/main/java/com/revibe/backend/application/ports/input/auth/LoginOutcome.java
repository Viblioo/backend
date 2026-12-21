package com.revibe.backend.application.ports.input.auth;

/**
 * Lo que devuelve el primer paso del login: una sesión ({@link LoginResult}) o, si el usuario tiene la 2FA activada,
 * una verificación pendiente del código ({@link TwoFactorChallenge}).
 */
public sealed interface LoginOutcome permits LoginResult, TwoFactorChallenge {
}
