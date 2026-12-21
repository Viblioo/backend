package com.revibe.backend.domain.model;

/**
 * Tipos de cambio que se replican en el grafo. Se guardan tal cual (FRIEND_ADDED...) en graph_outbox.event_type, que es
 * VARCHAR(40): ningún nombre puede pasar de 40 caracteres.
 */
public enum OutboxEventType {
    FRIEND_ADDED, EVENT_CREATED, USER_REGISTERED, EVENT_UPDATED, EVENT_LEFT, EVENT_JOINED, FOLLOW_ADDED, FOLLOW_REMOVED, FRIEND_REMOVED, USER_BLOCKED, USER_UNBLOCKED, USER_DELETED
}
