package com.revibe.backend.application.ports.input.account;

import java.util.List;
import java.util.UUID;

/** Sesiones activas del usuario: verlas y cerrarlas desde Ajustes. */
public interface SessionsUseCase {

    /** Sus sesiones, la usada más recientemente primero, marcando la de {@code currentToken}. */
    List<SessionView> list(UUID userId, String currentToken);

    /**
     * Cierra una sesión suya.
     *
     * @throws com.revibe.backend.domain.exception.SessionNotFoundException
     *             no existe o no es suya (404)
     */
    void revoke(UUID userId, String sessionId);

    /** Cierra todas sus sesiones menos la de {@code currentToken}. */
    void revokeOthers(UUID userId, String currentToken);
}
