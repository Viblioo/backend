package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DebtSimplifierTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    @Test
    void chainIsShortened() {
        // A le debe 5 a B (B pagó 5 por A) y B le debe 5 a C (C pagó 5 por B)
        List<UserBalance> balances = List.of(
                new UserBalance(A, 0, 500, 0, 0),
                new UserBalance(B, 500, 500, 0, 0),
                new UserBalance(C, 500, 0, 0, 0));

        assertThat(DebtSimplifier.simplify(balances)).containsExactly(new Transfer(A, C, 500));
    }

    @Test
    void nothingToDoWhenEveryoneIsEven() {
        assertThat(DebtSimplifier.simplify(List.of(UserBalance.empty(A), new UserBalance(B, 300, 300, 0, 0))))
                .isEmpty();
    }

    @Test
    void confirmedSettlementsCount() {
        // A debía 500 a C y ya le ha pagado 200
        List<UserBalance> balances = List.of(new UserBalance(A, 0, 500, 200, 0), new UserBalance(C, 500, 0, 0, 200));

        assertThat(DebtSimplifier.simplify(balances)).containsExactly(new Transfer(A, C, 300));
    }

    @Test
    void sevenPeopleNeedAtMostSixTransfersAndEveryoneEndsEven() {
        List<UserBalance> balances = sevenPeople();

        List<Transfer> transfers = DebtSimplifier.simplify(balances);

        assertThat(transfers).hasSizeLessThanOrEqualTo(6).allSatisfy(t -> assertThat(t.amountCents()).isPositive());
        Map<UUID, Long> after = new HashMap<>();
        balances.forEach(b -> after.put(b.userId(), b.balanceCents()));
        transfers.forEach(t -> {
            after.merge(t.fromUserId(), t.amountCents(), Long::sum);
            after.merge(t.toUserId(), -t.amountCents(), Long::sum);
        });
        assertThat(after.values()).containsOnly(0L);
    }

    @Test
    void sameResultWhateverTheInputOrder() {
        List<UserBalance> shuffled = new ArrayList<>(sevenPeople());
        Collections.reverse(shuffled);

        assertThat(DebtSimplifier.simplify(shuffled)).isEqualTo(DebtSimplifier.simplify(sevenPeople()));
    }

    @Test
    void balancesThatDoNotAddUpAreABug() {
        assertThatThrownBy(() -> DebtSimplifier.simplify(List.of(new UserBalance(A, 100, 0, 0, 0))))
                .isInstanceOf(IllegalStateException.class);
    }

    /** Los 4 tickets de la pantalla del Tricount (145,00 € entre 7). */
    private static List<UserBalance> sevenPeople() {
        List<UUID> people = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            people.add(UUID.fromString("00000000-0000-0000-0000-00000000000" + i));
        }
        Map<UUID, long[]> acc = new HashMap<>(); // [paid, owed]
        people.forEach(p -> acc.put(p, new long[2]));
        addExpense(acc, people.get(0), 3500, people);
        addExpense(acc, people.get(1), 4500, people.subList(0, 6));
        addExpense(acc, people.get(2), 2800, people);
        addExpense(acc, people.get(3), 1250, List.of(people.get(3), people.get(1), people.get(6)));
        return people.stream().map(p -> new UserBalance(p, acc.get(p)[0], acc.get(p)[1], 0, 0)).toList();
    }

    private static void addExpense(Map<UUID, long[]> acc, UUID payer, long amount, List<UUID> between) {
        acc.get(payer)[0] += amount;
        ExpenseSplitter.equal(amount, between).forEach(s -> acc.get(s.userId())[1] += s.amountCents());
    }
}
