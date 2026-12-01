package com.revibe.backend.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Amistad entre dos usuarios. La tabla guarda cada par una sola vez con CHECK (user_a < user_b), así que userA es
 * siempre el menor según el orden de PostgreSQL. Crear siempre con {@link #between(UUID, UUID)}.
 */
public record Friendship(UUID userA, UUID userB, Instant createdAt) {

    public static Friendship between(UUID a, UUID b) {
        return pgCompare(a, b) < 0 ? new Friendship(a, b, null) : new Friendship(b, a, null);
    }

    /**
     * Orden de uuid en PostgreSQL: byte a byte sin signo. UUID.compareTo de Java compara los long CON signo y no
     * coincide (p. ej. con ids que empiezan por 8-f), así que no se puede usar para cumplir el CHECK.
     */
    public static int pgCompare(UUID a, UUID b) {
        int high = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return high != 0 ? high : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
    }

    /** El otro miembro de la amistad. */
    public UUID other(UUID userId) {
        return userA.equals(userId) ? userB : userA;
    }
}
