package com.revibe.backend.application.ports.input.settlement;

import java.util.UUID;

public record ConfirmSettlementCommand(UUID eventId, UUID settlementId, UUID actorId) {
}
