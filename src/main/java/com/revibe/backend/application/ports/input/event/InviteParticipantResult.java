package com.revibe.backend.application.ports.input.event;

import java.util.List;
import java.util.UUID;

/** A quién se ha invitado y a quién no, con el motivo. */
public record InviteParticipantResult(List<UUID> invited, List<SkippedInvite> skipped) {
}
