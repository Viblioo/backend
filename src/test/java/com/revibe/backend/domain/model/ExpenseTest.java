package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.InvalidExpenseDataException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExpenseTest {

    private static final Instant NOW = Instant.parse("2026-12-04T18:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);
    private final UUID eventId = UUID.randomUUID();
    private final UUID payer = UUID.randomUUID();
    private final UUID creator = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @Test
    void createStripsDescription() {
        Expense e = expense("  Reserva terraza  ", 1000);

        assertThat(e.getDescription()).isEqualTo("Reserva terraza");
        assertThat(e.getId()).isNull();
        assertThat(e.isDeleted()).isFalse();
        assertThat(e.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void descriptionCannotBeBlankOrTooLong() {
        assertThatThrownBy(() -> expense("   ", 1000)).isInstanceOf(InvalidExpenseDataException.class);
        assertThatThrownBy(() -> expense("x".repeat(Expense.MAX_DESCRIPTION_LENGTH + 1), 1000))
                .isInstanceOf(InvalidExpenseDataException.class);
        assertThat(expense("x".repeat(Expense.MAX_DESCRIPTION_LENGTH), 1000).getDescription())
                .hasSize(Expense.MAX_DESCRIPTION_LENGTH);
    }

    @Test
    void amountLimits() {
        assertThatThrownBy(() -> expense("Taxi", 0)).isInstanceOf(InvalidExpenseDataException.class);
        assertThatThrownBy(() -> expense("Taxi", Expense.MAX_AMOUNT_CENTS + 1))
                .isInstanceOf(InvalidExpenseDataException.class);
        assertThat(expense("Taxi", Expense.MAX_AMOUNT_CENTS).getAmountCents()).isEqualTo(Expense.MAX_AMOUNT_CENTS);
    }

    @Test
    void sharesMustMatchTotal() {
        assertThatThrownBy(() -> Expense.create(eventId, payer, creator, "Taxi", 1000, SplitType.EXACT, TODAY,
                UUID.randomUUID(), List.of(new ExpenseShare(payer, 999)), NOW))
                .isInstanceOf(InvalidExpenseDataException.class);
    }

    @Test
    void whoCanEdit() {
        Expense e = expense("Taxi", 1000);

        assertThat(e.canBeEditedBy(creator, false)).isTrue();
        assertThat(e.canBeEditedBy(payer, false)).isTrue();
        assertThat(e.canBeEditedBy(other, true)).isTrue();
        assertThat(e.canBeEditedBy(other, false)).isFalse();
    }

    @Test
    void updateReplacesEverything() {
        Expense e = expense("Taxi", 1000);
        Instant later = NOW.plusSeconds(60);

        e.update(other, "Taxi vuelta", 1250, SplitType.EXACT, TODAY.minusDays(1),
                List.of(new ExpenseShare(other, 1250)), later);

        assertThat(e.getPayerId()).isEqualTo(other);
        assertThat(e.getAmountCents()).isEqualTo(1250);
        assertThat(e.getShares()).containsExactly(new ExpenseShare(other, 1250));
        assertThat(e.involves(payer)).isFalse();
        assertThat(e.involves(other)).isTrue();
        assertThat(e.getUpdatedAt()).isEqualTo(later);
    }

    @Test
    void deleteTwiceKeepsFirstDate() {
        Expense e = expense("Taxi", 1000);

        e.delete(NOW);
        e.delete(NOW.plusSeconds(60));

        assertThat(e.isDeleted()).isTrue();
        assertThat(e.getDeletedAt()).isEqualTo(NOW);
    }

    private Expense expense(String description, long amount) {
        return Expense.create(eventId, payer, creator, description, amount, SplitType.EQUAL, TODAY,
                UUID.randomUUID(), ExpenseSplitter.equal(amount, List.of(payer, creator)), NOW);
    }
}
