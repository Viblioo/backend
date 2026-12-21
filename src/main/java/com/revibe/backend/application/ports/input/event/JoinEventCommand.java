package com.revibe.backend.application.ports.input.event;

import java.util.UUID;

public record JoinEventCommand(UUID eventId, UUID userId) {
}
