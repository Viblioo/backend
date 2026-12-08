package com.revibe.backend.application.ports.input.expense;

import com.revibe.backend.domain.model.ExpenseShare;
import com.revibe.backend.domain.model.SplitType;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * @param spentAt
 *            null = hoy
 * @param participantIds
 *            solo en EQUAL; null o vacío = todos los aceptados
 * @param shares
 *            solo en EXACT
 */
public record CreateExpenseCommand(UUID eventId, UUID actorId, UUID clientRequestId, String description,
        long amountCents, UUID payerId, LocalDate spentAt, SplitType splitType, List<UUID> participantIds,
        List<ExpenseShare> shares) {
}
