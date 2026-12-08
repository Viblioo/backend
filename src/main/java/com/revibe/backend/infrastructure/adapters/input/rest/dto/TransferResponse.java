package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Transfer;
import java.util.UUID;

public record TransferResponse(UUID fromUserId, UUID toUserId, long amountCents) {

    public static TransferResponse from(Transfer t) {
        return new TransferResponse(t.fromUserId(), t.toUserId(), t.amountCents());
    }
}
