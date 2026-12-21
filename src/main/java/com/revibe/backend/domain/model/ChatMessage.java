package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidChatMessageException;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Un mensaje del chat de un evento (tabla event_message). El id es un UUIDv7 que genera la app: ordena por tiempo y es
 * el cursor de la paginación.
 */
@Getter
@AllArgsConstructor
public class ChatMessage {

    /** Longitud máxima del texto, en caracteres. Un único sitio: el DTO usa esta misma constante en su @Size. */
    public static final int MAX_BODY_LENGTH = 2000;

    private UUID id;
    private UUID eventId;
    private UUID senderId; // null en los mensajes SYSTEM
    private ChatMessageType messageType;
    private String body; // obligatorio en TEXT
    private String payload; // JSON en texto con los datos según el tipo; null en TEXT
    private UUID clientMessageId; // lo genera el cliente: si reintenta, no se duplica el mensaje
    private Instant createdAt;
    private Instant editedAt;
    private Instant deletedAt; // borrado suave

    /** Mensaje de texto de un participante. Se guarda sin espacios al principio ni al final. */
    public static ChatMessage text(UUID id, UUID eventId, UUID senderId, String body, UUID clientMessageId,
            Instant now) {
        String clean = body == null ? "" : body.strip();
        if (clean.isEmpty()) {
            throw new InvalidChatMessageException("body", "El mensaje no puede estar vacío");
        }
        if (clean.length() > MAX_BODY_LENGTH) {
            throw new InvalidChatMessageException("body", "Máximo " + MAX_BODY_LENGTH + " caracteres");
        }
        return new ChatMessage(id, eventId, senderId, ChatMessageType.TEXT, clean, null, clientMessageId, now, null,
                null);
    }

    /** Aviso del sistema ("X se ha unido"...): sin remitente, los datos van en el payload. */
    public static ChatMessage system(UUID id, UUID eventId, String payload, Instant now) {
        return new ChatMessage(id, eventId, null, ChatMessageType.SYSTEM, null, payload, null, now, null, null);
    }

    /**
     * Aviso de un gasto nuevo del Tricount. El concepto va en body (texto libre del usuario) y en el payload solo ids e
     * importes. clientMessageId = el clientRequestId del gasto, para que un reintento no lo duplique.
     */
    public static ChatMessage expense(UUID id, UUID eventId, UUID senderId, String body, String payload,
            UUID clientMessageId, Instant now) {
        return new ChatMessage(id, eventId, senderId, ChatMessageType.EXPENSE, body, payload, clientMessageId, now,
                null, null);
    }

    /** Aviso del sistema con texto (por ejemplo el concepto de un gasto borrado). */
    public static ChatMessage system(UUID id, UUID eventId, String body, String payload, Instant now) {
        return new ChatMessage(id, eventId, null, ChatMessageType.SYSTEM, body, payload, null, now, null, null);
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
