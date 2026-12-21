package com.revibe.backend.domain.exception;

/** Solo los participantes aceptados del evento pueden leer y escribir en su chat. */
public class ChatNotAvailableException extends RuntimeException {

    public ChatNotAvailableException() {
        super("No tienes acceso al chat de este evento");
    }
}
