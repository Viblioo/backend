package com.revibe.backend.application.ports.input.settlement;

import java.util.UUID;

public record CancelSettlementCommand(UUID eventId, UUID settlementId, UUID actorId) {
}
