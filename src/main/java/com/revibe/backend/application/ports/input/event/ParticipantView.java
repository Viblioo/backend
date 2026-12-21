package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Un participante tal como se muestra en la pestaña Participantes. El avatar ya va como URL. lastReadMessageId solo se
 * rellena si quien mira es participante aceptado (es el "visto" del chat).
 */
public record ParticipantView(UUID userId, String username, String firstName, @Nullable
String lastName, @Nullable
String avatarUrl, ParticipantRole role, ParticipantStatus status, @Nullable
UUID invitedBy, Instant joinedAt, @Nullable
UUID lastReadMessageId) {
}
