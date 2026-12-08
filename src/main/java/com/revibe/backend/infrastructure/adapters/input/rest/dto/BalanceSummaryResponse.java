package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.expense.BalanceSummary;
import java.util.List;

/** Cabecera del Tricount, balances de cada uno, transferencias sugeridas y pagos pendientes de confirmar. */
public record BalanceSummaryResponse(String currency, long totalCents, int expenseCount, long averagePerPersonCents,
        long myBalanceCents, List<UserBalanceResponse> balances, List<TransferResponse> suggestedTransfers,
        List<SettlementResponse> pendingSettlements) {

    public static BalanceSummaryResponse from(BalanceSummary s) {
        return new BalanceSummaryResponse(s.currency(), s.totalCents(), s.expenseCount(), s.averagePerPersonCents(),
                s.myBalanceCents(), s.balances().stream().map(UserBalanceResponse::from).toList(),
                s.suggestedTransfers().stream().map(TransferResponse::from).toList(),
                s.pendingSettlements().stream().map(p -> SettlementResponse.from(p, s.currency())).toList());
    }
}
