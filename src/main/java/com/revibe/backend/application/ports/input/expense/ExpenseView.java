package com.revibe.backend.application.ports.input.expense;

import com.revibe.backend.domain.model.Expense;

/**
 * Un gasto tal como lo ve un usuario.
 *
 * @param currency
 *            la del evento
 * @param canEdit
 *            si el que mira puede editarlo o borrarlo (para pintar el lápiz)
 */
public record ExpenseView(Expense expense, String currency, boolean canEdit) {
}
