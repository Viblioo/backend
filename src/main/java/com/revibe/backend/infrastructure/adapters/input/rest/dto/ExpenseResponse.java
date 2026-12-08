package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Expense;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Un gasto del Tricount. Importes en céntimos; canEdit para enseñar o no el lápiz. */
public record ExpenseResponse(UUID id, String description, long amountCents, String currency, UUID payerId,
        UUID createdBy, String splitType, LocalDate spentAt, Instant createdAt, Instant updatedAt,
        List<ExpenseShareResponse> shares, boolean canEdit) {

    public static ExpenseResponse from(Expense e, String currency, boolean canEdit) {
        return new ExpenseResponse(e.getId(), e.getDescription(), e.getAmountCents(), currency, e.getPayerId(),
                e.getCreatedBy(), e.getSplitType().name(), e.getSpentAt(), e.getCreatedAt(), e.getUpdatedAt(),
                e.getShares().stream().map(ExpenseShareResponse::from).toList(), canEdit);
    }
}
