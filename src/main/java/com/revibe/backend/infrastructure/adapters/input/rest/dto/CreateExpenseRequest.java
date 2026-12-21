package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.ExpenseShare;
import com.revibe.backend.domain.model.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Un gasto nuevo. Importes en céntimos. EQUAL reparte a partes iguales entre participantIds (o entre todos si no
 * viene); EXACT usa shares, que tienen que sumar amountCents.
 */
public record CreateExpenseRequest(
        @NotNull(message = "clientRequestId es obligatorio")
        UUID clientRequestId,

        @NotBlank @Size(max = Expense.MAX_DESCRIPTION_LENGTH)
        String description,

        @NotNull @Min(1) @Max(Expense.MAX_AMOUNT_CENTS)
        Long amountCents,

        @NotNull
        UUID payerId,

        LocalDate spentAt, // opcional; si no viene, hoy

        @NotNull @Pattern(regexp = "EQUAL|EXACT", message = "splitType debe ser EQUAL o EXACT")
        String splitType,

        List<@NotNull UUID> participantIds, // solo EQUAL

        @Valid
        List<ExpenseShareRequest> shares // solo EXACT
) {
    @AssertTrue(message = "EXACT necesita shares y EQUAL no los admite")
    public boolean isSplitConsistent() {
        return ExpenseSplitRules.consistent(splitType, participantIds, shares);
    }

    public SplitType splitTypeValue() {
        return SplitType.valueOf(splitType);
    }

    public List<ExpenseShare> domainShares() {
        return ExpenseSplitRules.toDomain(shares);
    }
}
