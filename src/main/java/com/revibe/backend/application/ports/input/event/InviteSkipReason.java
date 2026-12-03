package com.revibe.backend.application.ports.input.event;

/**
 * Por qué no se ha invitado a alguien. NOT_AVAILABLE junta no existe, no activo y bloqueo, para no revelar bloqueos.
 */
public enum InviteSkipReason {
    SELF, ALREADY_PARTICIPANT, ALREADY_INVITED, NOT_FRIEND, NOT_AVAILABLE
}
