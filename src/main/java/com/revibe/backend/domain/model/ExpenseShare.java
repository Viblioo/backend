package com.revibe.backend.domain.model;

import java.util.UUID;

/** Lo que le toca pagar a un usuario de un gasto (fila de expense_share), en céntimos. */
public record ExpenseShare(UUID userId, long amountCents) {
}
