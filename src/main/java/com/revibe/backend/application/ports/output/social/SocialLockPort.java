package com.revibe.backend.application.ports.output.social;

import java.util.UUID;

/**
 * Candado por pareja de usuarios que dura hasta el final de la transacción. Todo lo que cambia la relación entre dos
 * usuarios (seguir, dejar de seguir, bloquear, responder solicitudes) lo coge antes de leer nada, así esas operaciones
 * se ejecutan de una en una para cada pareja y las comprobaciones (bloqueo, follow inverso, solicitud pendiente) no se
 * quedan viejas. Tiene que llamarse dentro de una transacción.
 */
public interface SocialLockPort {

    /** Bloquea la pareja {a, b}; el orden no importa. */
    void lockPair(UUID a, UUID b);

    /**
     * Bloquea la pareja emisor/receptor de la solicitud {@code requestId} sin cargarla, para que la lectura posterior
     * ya vea el estado que dejó la transacción anterior. Si la solicitud no existe no hace nada.
     */
    void lockPairOfRequest(UUID requestId);
}
