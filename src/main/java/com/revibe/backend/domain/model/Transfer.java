package com.revibe.backend.domain.model;

import java.util.UUID;

/** Transferencia sugerida para saldar deudas: fromUser le paga amountCents a toUser. No se guarda. */
public record Transfer(UUID fromUserId, UUID toUserId, long amountCents) {
}
