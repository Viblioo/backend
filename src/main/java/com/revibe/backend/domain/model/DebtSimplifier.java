package com.revibe.backend.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Calcula las transferencias que liquidan todas las deudas de un evento. Trabaja con el balance neto de cada uno, así
 * que las cadenas se acortan solas: si A le debe 5 a B y B le debe 5 a C, B queda a 0 y sale solo "A paga 5 a C".
 * Voraz: el mayor deudor le paga al mayor acreedor hasta vaciar. Como mucho n-1 transferencias.
 */
public final class DebtSimplifier {

    private DebtSimplifier() {
    }

    public static List<Transfer> simplify(List<UserBalance> balances) {
        long total = balances.stream().mapToLong(UserBalance::balanceCents).sum();
        if (total != 0) {
            throw new IllegalStateException("Los balances del evento no suman 0 (suman " + total + ")");
        }

        // Importes siempre en positivo: lo que debe cada deudor y lo que le deben a cada acreedor
        List<Position> debtors = new ArrayList<>();
        List<Position> creditors = new ArrayList<>();
        for (UserBalance balance : balances) {
            long cents = balance.balanceCents();
            if (cents < 0) {
                debtors.add(new Position(balance.userId(), -cents));
            } else if (cents > 0) {
                creditors.add(new Position(balance.userId(), cents));
            }
        }
        // De mayor a menor; a igual importe, por userId para que el resultado no dependa del orden de entrada
        Comparator<Position> biggestFirst = Comparator.comparingLong(Position::getCents)
                .reversed()
                .thenComparing(Position::getUserId);
        debtors.sort(biggestFirst);
        creditors.sort(biggestFirst);

        List<Transfer> transfers = new ArrayList<>();
        int d = 0;
        int c = 0;
        while (d < debtors.size() && c < creditors.size()) {
            Position debtor = debtors.get(d);
            Position creditor = creditors.get(c);
            long amount = Math.min(debtor.cents, creditor.cents);

            transfers.add(new Transfer(debtor.userId, creditor.userId, amount));
            debtor.cents -= amount;
            creditor.cents -= amount;
            if (debtor.cents == 0) {
                d++;
            }
            if (creditor.cents == 0) {
                c++;
            }
        }
        return List.copyOf(transfers);
    }

    /** Lo que falta por pagar o cobrar de un usuario mientras se calculan las transferencias. */
    private static final class Position {
        private final UUID userId;
        private long cents;

        private Position(UUID userId, long cents) {
            this.userId = userId;
            this.cents = cents;
        }

        private UUID getUserId() {
            return userId;
        }

        private long getCents() {
            return cents;
        }
    }
}
