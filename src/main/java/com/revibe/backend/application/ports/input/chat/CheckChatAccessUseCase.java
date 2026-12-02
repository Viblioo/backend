package com.revibe.backend.application.ports.input.chat;

import java.util.UUID;

/**
 * Comprueba si el usuario puede usar el chat del evento. Lo usa el WebSocket al suscribirse, que no pasa por los otros
 * casos de uso.
 */
public interface CheckChatAccessUseCase {

    /**
     * No devuelve nada si tiene acceso. Si no, lanza EventNotFoundException (el evento no existe) o
     * ChatNotAvailableException (no es participante aceptado).
     */
    void checkAccess(UUID eventId, UUID userId);
}
