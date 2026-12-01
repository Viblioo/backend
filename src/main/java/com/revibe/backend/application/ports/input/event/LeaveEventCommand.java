package com.revibe.backend.application.ports.input.event;

import java.util.UUID;

public record LeaveEventCommand(UUID eventId, UUID userId) {
}
