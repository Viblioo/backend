package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidExpenseDataException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Calcula las filas de expense_share de un gasto. Sin estado: solo métodos estáticos. */
public final class ExpenseSplitter {

    private ExpenseSplitter() {
    }

    /**
     * Partes iguales. Los céntimos que sobran van de uno en uno a los primeros por orden de userId, para que el
     * resultado sea siempre el mismo: 10,00 entre 3 son 3,34 + 3,33 + 3,33.
     */
    public static List<ExpenseShare> equal(long amountCents, Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            throw new InvalidExpenseDataException("participantIds", "Elige al menos una persona para el reparto");
        }
        if (new HashSet<>(userIds).size() != userIds.size()) {
            throw new InvalidExpenseDataException("participantIds", "Hay personas repetidas en el reparto");
        }
        List<UUID> sorted = userIds.stream().sorted().toList();
        int n = sorted.size();
        long base = amountCents / n;
        long remainder = amountCents % n;

        List<ExpenseShare> shares = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            shares.add(new ExpenseShare(sorted.get(i), i < remainder ? base + 1 : base));
        }
        return List.copyOf(shares);
    }

    /** Importes exactos por persona. Cada uno mayor que 0 y la suma igual al total. */
    public static List<ExpenseShare> exact(long amountCents, List<ExpenseShare> shares) {
        if (shares == null || shares.isEmpty()) {
            throw new InvalidExpenseDataException("shares", "Indica cuánto le toca a cada persona");
        }
        Set<UUID> seen = new HashSet<>();
        long sum = 0;
        for (ExpenseShare share : shares) {
            if (share.userId() == null || !seen.add(share.userId())) {
                throw new InvalidExpenseDataException("shares", "Hay personas repetidas en el reparto");
            }
            if (share.amountCents() <= 0) {
                throw new InvalidExpenseDataException("shares", "Cada parte tiene que ser mayor que 0");
            }
            sum += share.amountCents();
        }
        if (sum != amountCents) {
            throw new InvalidExpenseDataException("shares",
                    "La suma de las partes (" + sum + ") no coincide con el total (" + amountCents + ")");
        }
        return shares.stream().sorted(Comparator.comparing(ExpenseShare::userId)).toList();
    }
}
