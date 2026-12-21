package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidExpenseDataException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Un gasto del Tricount de un evento (tabla expense + sus filas de expense_share). Importes en céntimos y en la moneda
 * del evento. El reparto (shares) lo calcula ExpenseSplitter; aquí solo se comprueba que cuadra con el total.
 */
@Getter
@AllArgsConstructor
public class Expense {

    /** Un único sitio para los límites: los DTO usan estas mismas constantes en sus anotaciones. */
    public static final int MAX_DESCRIPTION_LENGTH = 120;
    public static final long MAX_AMOUNT_CENTS = 100_000_000L; // 1.000.000,00

    private UUID id; // lo genera la BD/JPA; null hasta guardar
    private UUID eventId;
    private UUID payerId;
    private UUID createdBy;
    private String description;
    private long amountCents;
    private SplitType splitType;
    private LocalDate spentAt;
    private UUID clientRequestId; // lo genera el cliente: si reintenta, no se duplica el gasto
    private Instant createdAt;
    private Instant updatedAt;
    private Instant deletedAt; // borrado suave
    private List<ExpenseShare> shares;

    public static Expense create(UUID eventId, UUID payerId, UUID createdBy, String description, long amountCents,
            SplitType splitType, LocalDate spentAt, UUID clientRequestId, List<ExpenseShare> shares, Instant now) {
        String clean = validDescription(description);
        validateAmountAndShares(amountCents, shares);
        return new Expense(null, eventId, payerId, createdBy, clean, amountCents, splitType, spentAt, clientRequestId,
                now, now, null, List.copyOf(shares));
    }

    /** Sustituye todo el gasto (es un PUT): no hay campos opcionales que conservar. */
    public void update(UUID payerId, String description, long amountCents, SplitType splitType, LocalDate spentAt,
            List<ExpenseShare> shares, Instant now) {
        String clean = validDescription(description);
        validateAmountAndShares(amountCents, shares);
        this.payerId = payerId;
        this.description = clean;
        this.amountCents = amountCents;
        this.splitType = splitType;
        this.spentAt = spentAt;
        this.shares = List.copyOf(shares);
        this.updatedAt = now;
    }

    /** Borrado suave. Si ya estaba borrado no cambia nada. */
    public void delete(Instant now) {
        if (deletedAt == null) {
            this.deletedAt = now;
        }
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /** Pueden editar o borrar quien lo creó, quien lo pagó y los organizadores (owner o admin). */
    public boolean canBeEditedBy(UUID userId, boolean isOrganizer) {
        return isOrganizer || userId.equals(createdBy) || userId.equals(payerId);
    }

    /** Si el usuario está en el reparto. Al editar, vale mantener a alguien que ya estaba aunque se haya ido. */
    public boolean involves(UUID userId) {
        return shares.stream().anyMatch(share -> share.userId().equals(userId));
    }

    private static String validDescription(String description) {
        String clean = description == null ? "" : description.strip();
        if (clean.isEmpty()) {
            throw new InvalidExpenseDataException("description", "El concepto no puede estar vacío");
        }
        if (clean.length() > MAX_DESCRIPTION_LENGTH) {
            throw new InvalidExpenseDataException("description", "Máximo " + MAX_DESCRIPTION_LENGTH + " caracteres");
        }
        return clean;
    }

    /** Última defensa: el splitter ya lo garantiza, pero un gasto que no cuadra rompería todos los balances. */
    private static void validateAmountAndShares(long amountCents, List<ExpenseShare> shares) {
        if (amountCents < 1 || amountCents > MAX_AMOUNT_CENTS) {
            throw new InvalidExpenseDataException("amountCents", "El importe debe estar entre 0,01 y 1.000.000,00");
        }
        if (shares == null || shares.isEmpty()) {
            throw new InvalidExpenseDataException("shares", "El gasto tiene que repartirse al menos entre una persona");
        }
        long sum = shares.stream().mapToLong(ExpenseShare::amountCents).sum();
        if (sum != amountCents) {
            throw new InvalidExpenseDataException("shares",
                    "La suma de las partes (" + sum + ") no coincide con el total (" + amountCents + ")");
        }
    }
}
