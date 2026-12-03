package com.revibe.backend.application.ports.output.event;

import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Un participante con sus datos públicos, tal como sale de la base de datos. Lleva la key del avatar, no la URL: la URL
 * la pone el servicio. joinedAt es el created_at de la fila (cuándo llegó al evento); no se usa updated_at porque
 * también cambia al leer el chat.
 */
public record ParticipantSummary(UUID userId, String username, String firstName, @Nullable
String lastName, @Nullable
String avatarKey, ParticipantRole role, ParticipantStatus status, @Nullable
UUID invitedBy, Instant joinedAt, @Nullable
UUID lastReadMessageId) {
}
