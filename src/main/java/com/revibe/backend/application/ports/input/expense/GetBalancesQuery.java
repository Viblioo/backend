package com.revibe.backend.application.ports.input.expense;

import java.util.UUID;

public record GetBalancesQuery(UUID eventId, UUID viewerId) {
}
