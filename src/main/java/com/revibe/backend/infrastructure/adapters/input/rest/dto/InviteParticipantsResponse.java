package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.event.InviteParticipantResult;
import java.util.List;
import java.util.UUID;

/** A quién se ha invitado y a quién no, con el motivo, para que la app lo muestre. */
public record InviteParticipantsResponse(List<UUID> invited, List<SkippedInviteResponse> skipped) {

    public static InviteParticipantsResponse from(InviteParticipantResult result) {
        return new InviteParticipantsResponse(result.invited(),
                result.skipped().stream().map(SkippedInviteResponse::from).toList());
    }
}
