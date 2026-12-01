package com.revibe.backend.domain.model;

import java.time.Instant;
import java.util.UUID;

/** blockerId ha bloqueado a blockedId. */
public record UserBlock(UUID blockerId, UUID blockedId, Instant createdAt) {

    public static UserBlock of(UUID blockerId, UUID blockedId) {
        return new UserBlock(blockerId, blockedId, null);
    }
}
