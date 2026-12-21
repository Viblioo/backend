package com.revibe.backend.application.ports.input.event;

import java.util.Set;
import java.util.UUID;

public record InviteParticipantCommand(UUID eventId, UUID inviterId, Set<UUID> userIds) {
}
