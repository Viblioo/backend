package com.revibe.backend.domain.model;

import java.time.Instant;
import java.util.UUID;

/** followerId sigue a followedId (relación en un solo sentido). */
public record Follow(UUID followerId, UUID followedId, Instant createdAt) {

    public static Follow of(UUID followerId, UUID followedId) {
        return new Follow(followerId, followedId, null);
    }
}
