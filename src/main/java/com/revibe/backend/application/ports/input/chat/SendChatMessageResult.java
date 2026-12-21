package com.revibe.backend.application.ports.input.chat;

import com.revibe.backend.domain.model.ChatMessage;

/**
 * Resultado de enviar un mensaje. created es false cuando era un reintento (mismo clientMessageId) y se devuelve el
 * mensaje guardado: el controller responde 200 en vez de 201 y no se vuelve a publicar en tiempo real.
 */
public record SendChatMessageResult(ChatMessage message, boolean created) {

    @Override
    public String toString() {
        return "SendChatMessageResult[messageId=%s, created=%s]".formatted(message.getId(), created);
    }
}
