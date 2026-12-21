package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.UserBalance;
import java.util.UUID;

/** balanceCents positivo: le deben. Negativo: debe. */
public record UserBalanceResponse(UUID userId, long paidCents, long owedCents, long sentCents, long receivedCents,
        long balanceCents) {

    public static UserBalanceResponse from(UserBalance b) {
        return new UserBalanceResponse(b.userId(), b.paidCents(), b.owedCents(), b.sentCents(), b.receivedCents(),
                b.balanceCents());
    }
}
