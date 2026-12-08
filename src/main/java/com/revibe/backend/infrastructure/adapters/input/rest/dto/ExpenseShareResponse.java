package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.ExpenseShare;
import java.util.UUID;

public record ExpenseShareResponse(UUID userId, long amountCents) {

    public static ExpenseShareResponse from(ExpenseShare share) {
        return new ExpenseShareResponse(share.userId(), share.amountCents());
    }
}
