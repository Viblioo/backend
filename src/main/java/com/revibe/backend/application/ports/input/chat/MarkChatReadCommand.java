package com.revibe.backend.application.ports.input.chat;

import java.util.UUID;

/** Marcar el chat como leído hasta messageId (incluido). */
public record MarkChatReadCommand(UUID eventId, UUID userId, UUID messageId) {
}
