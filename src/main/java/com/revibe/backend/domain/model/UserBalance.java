package com.revibe.backend.domain.model;

import java.util.UUID;

/**
 * Cuentas de un usuario en el Tricount de un evento, en céntimos. Solo gastos no borrados y liquidaciones confirmadas.
 *
 * @param paidCents
 *            lo que ha pagado
 * @param owedCents
 *            lo que le toca de los gastos
 * @param sentCents
 *            liquidaciones que ha pagado
 * @param receivedCents
 *            liquidaciones que ha cobrado
 */
public record UserBalance(UUID userId, long paidCents, long owedCents, long sentCents, long receivedCents) {

    /** Positivo: le deben. Negativo: debe. La suma de todos los del evento es siempre 0. */
    public long balanceCents() {
        return paidCents - owedCents + sentCents - receivedCents;
    }

    /** Alguien sin movimientos (para que salgan todos los participantes aunque estén a 0). */
    public static UserBalance empty(UUID userId) {
        return new UserBalance(userId, 0, 0, 0, 0);
    }
}
