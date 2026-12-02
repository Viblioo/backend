package com.revibe.backend.application.ports.output.chat;

import com.revibe.backend.domain.model.ChatMessage;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatMessageRepositoryPort {

    /**
     * Inserta el mensaje si no existe ya otro del mismo remitente con el mismo clientMessageId (INSERT ... ON CONFLICT
     * DO NOTHING). Devuelve false si ya existía. No lanza por el duplicado: así un reintento simultáneo no aborta la
     * transacción.
     */
    boolean insertIfAbsent(ChatMessage message);

    /** El mensaje que ya envió ese remitente con ese clientMessageId (para devolverlo en un reintento). */
    Optional<ChatMessage> findBySenderAndClientMessageId(UUID senderId, UUID clientMessageId);

    /** El mensaje solo si es de ese evento. */
    Optional<ChatMessage> findByIdAndEvent(UUID messageId, UUID eventId);

    /** Los últimos {@code limit} mensajes del evento, del más nuevo al más viejo. */
    List<ChatMessage> findLatest(UUID eventId, int limit);

    /** Mensajes con id menor que {@code beforeId}, del más nuevo al más viejo. */
    List<ChatMessage> findBefore(UUID eventId, UUID beforeId, int limit);

    /** Mensajes con id mayor que {@code afterId}, del más viejo al más nuevo. */
    List<ChatMessage> findAfter(UUID eventId, UUID afterId, int limit);
}
