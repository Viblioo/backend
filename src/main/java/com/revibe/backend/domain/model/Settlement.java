package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidSettlementException;
import com.revibe.backend.domain.exception.SettlementActionNotAllowedException;
import com.revibe.backend.domain.exception.SettlementNotPendingException;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Una liquidación del Tricount (tabla settlement): fromUser le paga a toUser. Solo cuenta en el balance cuando está
 * confirmada. Si la registra el deudor queda pendiente hasta que el acreedor la confirme; si la registra el acreedor
 * ("me ha pagado") nace confirmada. Por eso una pendiente siempre la creó fromUser.
 */
@Getter
@AllArgsConstructor
public class Settlement {

    private UUID id; // lo genera la BD/JPA; null hasta guardar
    private UUID eventId;
    private UUID fromUserId;
    private UUID toUserId;
    private long amountCents;
    private Instant confirmedAt; // null mientras está pendiente
    private UUID clientRequestId;
    private Instant createdAt;

    public static Settlement register(UUID eventId, UUID actorId, UUID fromUserId, UUID toUserId, long amountCents,
            UUID clientRequestId, Instant now) {
        if (fromUserId.equals(toUserId)) {
            throw new InvalidSettlementException("toUserId", "No puedes registrar un pago a ti mismo");
        }
        if (amountCents < 1 || amountCents > Expense.MAX_AMOUNT_CENTS) {
            throw new InvalidSettlementException("amountCents", "El importe debe estar entre 0,01 y 1.000.000,00");
        }
        if (!actorId.equals(fromUserId) && !actorId.equals(toUserId)) {
            throw SettlementActionNotAllowedException.register();
        }
        Instant confirmedAt = actorId.equals(toUserId) ? now : null;
        return new Settlement(null, eventId, fromUserId, toUserId, amountCents, confirmedAt, clientRequestId, now);
    }

    /** Solo el que recibe el dinero puede confirmar que lo ha recibido. */
    public void confirm(UUID actorId, Instant now) {
        if (!actorId.equals(toUserId)) {
            throw SettlementActionNotAllowedException.confirm();
        }
        if (!isPending()) {
            throw new SettlementNotPendingException();
        }
        this.confirmedAt = now;
    }

    /** Una pendiente la puede cancelar quien paga o rechazar quien cobra. Una confirmada ya no se toca. */
    public void checkCanBeCancelledBy(UUID actorId) {
        if (!isPending()) {
            throw new SettlementNotPendingException();
        }
        if (!actorId.equals(fromUserId) && !actorId.equals(toUserId)) {
            throw SettlementActionNotAllowedException.cancel();
        }
    }

    public boolean isPending() {
        return confirmedAt == null;
    }
}
