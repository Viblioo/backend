package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.chat.MarkChatReadResult;
import java.util.UUID;

/** Hasta dónde ha leído el usuario (puede ser más adelante que lo pedido si otro dispositivo ya marcó más). */
public record MarkChatReadResponse(UUID eventId, UUID lastReadMessageId) {

    public static MarkChatReadResponse from(MarkChatReadResult result) {
        return new MarkChatReadResponse(result.eventId(), result.lastReadMessageId());
    }
}
