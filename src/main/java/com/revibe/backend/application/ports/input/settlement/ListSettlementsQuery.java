package com.revibe.backend.application.ports.input.settlement;

import java.util.UUID;

public record ListSettlementsQuery(UUID eventId, UUID viewerId) {
}
