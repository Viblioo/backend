package com.revibe.backend.application.ports.output.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ChatRecipientsPort {

    /**
     * Participantes aceptados y activos del plan a los que avisar de un mensaje de {@code senderId}: sin él, sin quien
     * tiene el chat silenciado en {@code now} y sin nadie con un bloqueo con él.
     */
    List<UUID> findChatRecipients(UUID eventId, UUID senderId, Instant now);
}
