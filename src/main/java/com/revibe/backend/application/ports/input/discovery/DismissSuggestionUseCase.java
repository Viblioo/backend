package com.revibe.backend.application.ports.input.discovery;

import java.util.UUID;

/**
 * "No me interesa": la persona o el plan deja de salir en las recomendaciones de {@code viewerId}. Solo afecta a eso:
 * se le puede seguir buscando, siguiendo o viendo. Todo es idempotente.
 */
public interface DismissSuggestionUseCase {

    /** 404 si no existe, no está activo o hay un bloqueo. */
    void dismissUser(UUID viewerId, UUID userId);

    void restoreUser(UUID viewerId, UUID userId);

    /** 404 si no existe o no puede verlo. */
    void dismissEvent(UUID viewerId, UUID eventId);

    void restoreEvent(UUID viewerId, UUID eventId);
}
