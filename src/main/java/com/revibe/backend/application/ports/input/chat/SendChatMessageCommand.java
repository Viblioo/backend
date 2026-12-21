package com.revibe.backend.application.ports.input.chat;

import java.util.UUID;

/**
 * Enviar un mensaje de texto al chat de un evento. clientMessageId lo genera el cliente: si reintenta el envío con el
 * mismo id, se devuelve el mensaje que ya estaba guardado en vez de duplicarlo.
 */
public record SendChatMessageCommand(UUID eventId, UUID senderId, String body, UUID clientMessageId) {

    // El texto es privado del chat: que no salga en los logs
    @Override
    public String toString() {
        return "SendChatMessageCommand[eventId=%s, senderId=%s, clientMessageId=%s]".formatted(eventId, senderId,
                clientMessageId);
    }
}
