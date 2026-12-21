package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Settlement;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Un pago entre dos personas del plan. status PENDING hasta que quien cobra lo confirma. */
public record SettlementResponse(UUID id, UUID fromUserId, UUID toUserId, long amountCents, String currency,
        String status, Instant createdAt, @Nullable
        Instant confirmedAt) {

    public static SettlementResponse from(Settlement s, String currency) {
        return new SettlementResponse(s.getId(), s.getFromUserId(), s.getToUserId(), s.getAmountCents(), currency,
                s.isPending() ? "PENDING" : "CONFIRMED", s.getCreatedAt(), s.getConfirmedAt());
    }
}
