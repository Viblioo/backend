package com.revibe.backend.application.ports.input.expense;

import java.util.UUID;

public record ListExpensesQuery(UUID eventId, UUID viewerId) {
}
