package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.fasterxml.jackson.annotation.JsonRawValue;
import com.revibe.backend.domain.model.ChatMessage;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Un mensaje del chat. Es también lo que se envía por WebSocket: el cliente parsea lo mismo por los dos lados.
 * <p>
 * type en minúsculas ("text", "system", "expense"). payload sale como JSON, no como texto. Si el mensaje está borrado,
 * body y payload van a null y deleted a true.
 */
public record ChatMessageResponse(UUID id, UUID eventId, UUID senderId, String type, String body,
        @JsonRawValue
        String payload, UUID clientMessageId, Instant createdAt, Instant editedAt, boolean deleted) {

    public static ChatMessageResponse from(ChatMessage message) {
        boolean deleted = message.isDeleted();
        return new ChatMessageResponse(message.getId(), message.getEventId(), message.getSenderId(),
                message.getMessageType().name().toLowerCase(Locale.ROOT), deleted ? null : message.getBody(),
                deleted ? null : message.getPayload(), message.getClientMessageId(), message.getCreatedAt(),
                message.getEditedAt(), deleted);
    }
}
