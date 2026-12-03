package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.ParticipantView;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Un participante de la pestaña Participantes. role y status en minúsculas; el avatar ya como URL. lastReadMessageId es
 * null si no participas en el evento.
 */
public record ParticipantResponse(UUID userId, String username, String firstName, @Nullable
String lastName, @Nullable
String avatarUrl, String role, String status, @Nullable
UUID invitedBy, Instant joinedAt, @Nullable
UUID lastReadMessageId) {

    public static ParticipantResponse from(ParticipantView view) {
        return new ParticipantResponse(view.userId(), view.username(), view.firstName(), view.lastName(),
                view.avatarUrl(), view.role().name().toLowerCase(Locale.ROOT),
                view.status().name().toLowerCase(Locale.ROOT), view.invitedBy(), view.joinedAt(),
                view.lastReadMessageId());
    }
}
