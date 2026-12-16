package com.revibe.backend.domain.exception;

/** No se puede quitar a este participante del evento. Una factoría por cada motivo, como EventNotJoinableException. */
public class ParticipantNotRemovableException extends RuntimeException {

    private ParticipantNotRemovableException(String message) {
        super(message);
    }

    public static ParticipantNotRemovableException notOrganizer() {
        return new ParticipantNotRemovableException("Solo el organizador o un admin puede quitar participantes");
    }

    public static ParticipantNotRemovableException owner() {
        return new ParticipantNotRemovableException("No se puede quitar al creador del evento");
    }

    public static ParticipantNotRemovableException self() {
        return new ParticipantNotRemovableException("No puedes quitarte a ti mismo: usa salir del evento");
    }

    public static ParticipantNotRemovableException adminByAdmin() {
        return new ParticipantNotRemovableException("Solo el creador del evento puede quitar a un admin");
    }
}
