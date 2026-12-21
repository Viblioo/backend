package com.revibe.backend.application.ports.input.settlement;

import java.util.UUID;

/** fromUserId le paga a toUserId. El actor tiene que ser uno de los dos. */
public record CreateSettlementCommand(UUID eventId, UUID actorId, UUID clientRequestId, UUID fromUserId,
        UUID toUserId, long amountCents) {
}
