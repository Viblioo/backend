package com.revibe.backend.domain.model;

public enum ParticipantStatus {
    INVITED, REQUESTED, ACCEPTED, DECLINED, LEFT,
    /** Expulsado: no puede volver a unirse salvo que un organizador le invite otra vez. */
    REMOVED
}
