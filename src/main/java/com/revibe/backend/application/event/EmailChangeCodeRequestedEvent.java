package com.revibe.backend.application.event;

/** Hay que enviar al email nuevo el código para confirmar el cambio. */
public record EmailChangeCodeRequestedEvent(String newEmail, String code) {

    @Override
    public String toString() {
        return "EmailChangeCodeRequestedEvent[newEmail=%s]".formatted(newEmail);
    }
}
