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

/** PUT: el gasto entero, con las mismas reglas que al crearlo. spentAt null = se queda la que tenía. */
public record UpdateExpenseRequest(
        @NotBlank @Size(max = Expense.MAX_DESCRIPTION_LENGTH)
        String description,

        @NotNull @Min(1) @Max(Expense.MAX_AMOUNT_CENTS)
        Long amountCents,

        @NotNull
        UUID payerId,

        LocalDate spentAt,

        @NotNull @Pattern(regexp = "EQUAL|EXACT", message = "splitType debe ser EQUAL o EXACT")
        String splitType,

        List<@NotNull UUID> participantIds,

        @Valid
        List<ExpenseShareRequest> shares) {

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
