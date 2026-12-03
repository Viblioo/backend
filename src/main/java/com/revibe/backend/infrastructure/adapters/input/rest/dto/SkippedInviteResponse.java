package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.SkippedInvite;
import java.util.Locale;
import java.util.UUID;

/**
 * Un usuario que no se ha invitado. reason: self, already_participant, already_invited, not_friend o not_available.
 */
public record SkippedInviteResponse(UUID userId, String reason) {

    public static SkippedInviteResponse from(SkippedInvite skipped) {
        return new SkippedInviteResponse(skipped.userId(), skipped.reason().name().toLowerCase(Locale.ROOT));
    }
}
