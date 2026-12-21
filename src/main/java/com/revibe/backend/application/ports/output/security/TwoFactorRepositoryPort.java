package com.revibe.backend.application.ports.output.security;

import com.revibe.backend.domain.model.TwoFactor;
import java.util.Optional;
import java.util.UUID;

/** Tabla user_2fa. El secreto entra y sale en claro; cómo se cifra en la BD lo decide el adaptador. */
public interface TwoFactorRepositoryPort {

    Optional<TwoFactor> findByUserId(UUID userId);

    /** Inserta o sustituye la fila del usuario. */
    void save(TwoFactor twoFactor);

    /** Quita la 2FA del usuario (desactivarla o borrar la cuenta). Sin fila no hace nada. */
    void delete(UUID userId);
}
