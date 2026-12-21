package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Expense;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** fromUserId le paga amountCents a toUserId. Tú tienes que ser uno de los dos. */
public record CreateSettlementRequest(@NotNull(message = "clientRequestId es obligatorio")
UUID clientRequestId, @NotNull
UUID fromUserId, @NotNull
UUID toUserId, @NotNull @Min(1) @Max(Expense.MAX_AMOUNT_CENTS)
Long amountCents) {
}
