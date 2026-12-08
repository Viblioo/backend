package com.revibe.backend.application.ports.input.expense;

import java.util.UUID;

public record DeleteExpenseCommand(UUID eventId, UUID expenseId, UUID actorId) {
}
