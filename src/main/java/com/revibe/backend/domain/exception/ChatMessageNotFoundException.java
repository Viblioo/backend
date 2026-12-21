package com.revibe.backend.domain.exception;

/** El mensaje no existe o no es de ese evento (no distinguimos para no revelar mensajes de otros chats). */
public class ChatMessageNotFoundException extends RuntimeException {

    public ChatMessageNotFoundException() {
        super("Mensaje no encontrado");
    }
}
