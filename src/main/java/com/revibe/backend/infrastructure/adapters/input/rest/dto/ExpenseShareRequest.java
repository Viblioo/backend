package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.ExpenseShare;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Lo que le toca a una persona en un reparto EXACT, en céntimos. */
public record ExpenseShareRequest(@NotNull
UUID userId, @NotNull @Min(1) @Max(Expense.MAX_AMOUNT_CENTS)
Long amountCents) {

    public ExpenseShare toDomain() {
        return new ExpenseShare(userId, amountCents);
    }
}
