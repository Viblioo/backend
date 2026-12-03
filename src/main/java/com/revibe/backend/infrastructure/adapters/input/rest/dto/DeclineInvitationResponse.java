package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.DeclineInvitationResult;
import java.util.Locale;
import java.util.UUID;

/** Lo que devolvemos al rechazar una invitación: con qué estado ha quedado el usuario (siempre "declined"). */
public record DeclineInvitationResponse(UUID eventId, UUID userId, String status) {

    public static DeclineInvitationResponse from(DeclineInvitationResult result) {
        return new DeclineInvitationResponse(result.eventId(), result.userId(),
                result.status().name().toLowerCase(Locale.ROOT));
    }
}
