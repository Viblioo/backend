package com.revibe.backend.application.ports.input.expense;

import com.revibe.backend.domain.model.ExpenseShare;
import com.revibe.backend.domain.model.SplitType;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Es un PUT: llega el gasto entero. Mismas reglas que CreateExpenseCommand para participantIds y shares. */
public record UpdateExpenseCommand(UUID eventId, UUID expenseId, UUID actorId, String description, long amountCents,
        UUID payerId, LocalDate spentAt, SplitType splitType, List<UUID> participantIds, List<ExpenseShare> shares) {
}
