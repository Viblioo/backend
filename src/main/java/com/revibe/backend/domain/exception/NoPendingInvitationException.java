package com.revibe.backend.domain.exception;

/** El usuario intenta rechazar una invitación que no tiene (nunca la tuvo, ya la aceptó o ya la rechazó). */
public class NoPendingInvitationException extends RuntimeException {

    public NoPendingInvitationException() {
        super("No tienes una invitación pendiente en este evento");
    }
}
