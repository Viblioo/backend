package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.InvalidExpenseDataException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExpenseSplitterTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    @Test
    void equalGivesLeftoverCentsToLowestIds() {
        List<ExpenseShare> shares = ExpenseSplitter.equal(1000, List.of(C, A, B));

        assertThat(shares).containsExactly(new ExpenseShare(A, 334), new ExpenseShare(B, 333),
                new ExpenseShare(C, 333));
    }

    @Test
    void equalWithFewerCentsThanPeople() {
        assertThat(ExpenseSplitter.equal(1, List.of(A, B, C))).containsExactly(new ExpenseShare(A, 1),
                new ExpenseShare(B, 0), new ExpenseShare(C, 0));
    }

    @Test
    void equalBetweenOnePersonTakesEverything() {
        assertThat(ExpenseSplitter.equal(3500, List.of(B))).containsExactly(new ExpenseShare(B, 3500));
    }

    @Test
    void equalNeedsSomeone() {
        assertThatThrownBy(() -> ExpenseSplitter.equal(1000, List.of()))
                .isInstanceOf(InvalidExpenseDataException.class);
    }

    @Test
    void equalRejectsDuplicates() {
        assertThatThrownBy(() -> ExpenseSplitter.equal(1000, List.of(A, A)))
                .isInstanceOf(InvalidExpenseDataException.class);
    }

    @Test
    void exactKeepsAmountsSortedByUser() {
        List<ExpenseShare> shares = ExpenseSplitter.exact(1000,
                List.of(new ExpenseShare(B, 700), new ExpenseShare(A, 300)));

        assertThat(shares).containsExactly(new ExpenseShare(A, 300), new ExpenseShare(B, 700));
    }

    @Test
    void exactMustAddUpToTotal() {
        assertThatThrownBy(() -> ExpenseSplitter.exact(1000,
                List.of(new ExpenseShare(A, 300), new ExpenseShare(B, 600))))
                .isInstanceOf(InvalidExpenseDataException.class)
                .hasMessageContaining("900")
                .hasMessageContaining("1000");
    }

    @Test
    void exactRejectsZeroAndDuplicates() {
        assertThatThrownBy(() -> ExpenseSplitter.exact(1000,
                List.of(new ExpenseShare(A, 1000), new ExpenseShare(B, 0))))
                .isInstanceOf(InvalidExpenseDataException.class);
        assertThatThrownBy(() -> ExpenseSplitter.exact(1000,
                List.of(new ExpenseShare(A, 500), new ExpenseShare(A, 500))))
                .isInstanceOf(InvalidExpenseDataException.class);
    }
}
