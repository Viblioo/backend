package com.revibe.backend.application.ports.input.account;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Borrar la cuenta (lo exigen Google Play y el RGPD). Al momento y sin vuelta atrás. */
public interface DeleteAccountUseCase {

    /**
     * Borra la cuenta: anonimiza sus datos, borra sus fotos y cierra todas sus sesiones.
     *
     * @param code
     *            código 2FA (de la app o de respaldo); obligatorio solo si tiene la 2FA activada
     * @throws com.revibe.backend.domain.exception.InvalidUserDataException
     *             contraseña (password) o código (code) incorrectos o que faltan
     * @throws com.revibe.backend.domain.exception.TooManyRequestsException
     *             demasiados fallos seguidos
     */
    void delete(UUID userId, String password, @Nullable
    String code);
}
