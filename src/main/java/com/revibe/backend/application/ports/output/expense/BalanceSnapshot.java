package com.revibe.backend.application.ports.output.expense;

import com.revibe.backend.domain.model.UserBalance;
import java.util.List;

/**
 * @param totalCents
 *            suma de los gastos no borrados
 * @param expenseCount
 *            número de gastos no borrados
 */
public record BalanceSnapshot(long totalCents, int expenseCount, List<UserBalance> balances) {
}
