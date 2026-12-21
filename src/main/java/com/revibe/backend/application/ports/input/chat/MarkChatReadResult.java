package com.revibe.backend.application.ports.input.chat;

import java.util.UUID;

/**
 * Hasta dónde ha leído el usuario después de marcar. Puede ser un mensaje posterior al pedido si otro dispositivo ya
 * había marcado más adelante: el puntero nunca retrocede.
 */
public record MarkChatReadResult(UUID eventId, UUID lastReadMessageId) {
}
