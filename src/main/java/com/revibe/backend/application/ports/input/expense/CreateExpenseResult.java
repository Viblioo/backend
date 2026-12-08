package com.revibe.backend.application.ports.input.expense;

import com.revibe.backend.domain.model.Expense;

/**
 * @param currency
 *            la del evento: la tabla expense no la guarda
 * @param created
 *            false si era un reintento con el mismo clientRequestId (el controlador responde 200, no 201)
 */
public record CreateExpenseResult(Expense expense, String currency, boolean created) {
}
