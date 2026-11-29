package com.revibe.backend.application.ports.output.security;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Verificaciones de login pendientes del código 2FA: la contraseña ya es correcta y falta el segundo paso. El token no
 * es una sesión, solo sirve para POST /auth/login/2fa.
 */
public interface LoginChallengePort {

    /** Crea una verificación para el usuario y devuelve su token en claro. */
    String create(UUID userId);

    Optional<UUID> find(String token);

    void delete(String token);

    Duration ttl();
}
