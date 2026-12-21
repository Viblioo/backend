package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.ExpenseShare;
import java.util.List;
import java.util.UUID;

/** Comprobación de forma compartida por los requests de gasto. Lo demás lo valida el dominio. */
final class ExpenseSplitRules {

    private ExpenseSplitRules() {
    }

    static boolean consistent(String splitType, List<UUID> participantIds, List<ExpenseShareRequest> shares) {
        if (splitType == null) {
            return true; // eso ya lo cubre @NotNull
        }
        boolean hasShares = shares != null && !shares.isEmpty();
        boolean hasParticipants = participantIds != null && !participantIds.isEmpty();
        return "EXACT".equals(splitType) ? hasShares && !hasParticipants : !hasShares;
    }

    static List<ExpenseShare> toDomain(List<ExpenseShareRequest> shares) {
        return shares == null ? null : shares.stream().map(ExpenseShareRequest::toDomain).toList();
    }
}
