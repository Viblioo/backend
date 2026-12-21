package com.revibe.backend.application.event;

import com.revibe.backend.domain.model.ChatMessage;

/**
 * Se ha guardado un mensaje nuevo en el chat. Se publica dentro de la transacción y el listener lo reparte en tiempo
 * real (Redis -> STOMP) cuando hace commit.
 */
public record ChatMessageSentEvent(ChatMessage message) {

    // El texto es privado del chat: que no salga en los logs
    @Override
    public String toString() {
        return "ChatMessageSentEvent[messageId=%s, eventId=%s]".formatted(message.getId(), message.getEventId());
    }
}
