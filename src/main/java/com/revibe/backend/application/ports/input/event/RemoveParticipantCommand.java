package com.revibe.backend.application.ports.input.event;

import java.util.UUID;

public record RemoveParticipantCommand(UUID eventId, UUID actorId, UUID targetUserId) {
}
