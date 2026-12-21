package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.InvalidSettlementException;
import com.revibe.backend.domain.exception.SettlementActionNotAllowedException;
import com.revibe.backend.domain.exception.SettlementNotPendingException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementTest {

    private static final Instant NOW = Instant.parse("2026-12-04T18:00:00Z");
    private final UUID eventId = UUID.randomUUID();
    private final UUID debtor = UUID.randomUUID();
    private final UUID creditor = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @Test
    void registeredByDebtorStaysPending() {
        assertThat(register(debtor).isPending()).isTrue();
    }

    @Test
    void registeredByCreditorIsConfirmedAtOnce() {
        Settlement s = register(creditor);

        assertThat(s.isPending()).isFalse();
        assertThat(s.getConfirmedAt()).isEqualTo(NOW);
    }

    @Test
    void someoneElseCannotRegister() {
        assertThatThrownBy(() -> register(other)).isInstanceOf(SettlementActionNotAllowedException.class);
    }

    @Test
    void invalidData() {
        assertThatThrownBy(() -> Settlement.register(eventId, debtor, debtor, debtor, 500, UUID.randomUUID(), NOW))
                .isInstanceOf(InvalidSettlementException.class);
        assertThatThrownBy(() -> Settlement.register(eventId, debtor, debtor, creditor, 0, UUID.randomUUID(), NOW))
                .isInstanceOf(InvalidSettlementException.class);
    }

    @Test
    void onlyCreditorConfirmsAndOnlyOnce() {
        Settlement s = register(debtor);

        assertThatThrownBy(() -> s.confirm(debtor, NOW)).isInstanceOf(SettlementActionNotAllowedException.class);
        s.confirm(creditor, NOW.plusSeconds(5));
        assertThat(s.getConfirmedAt()).isEqualTo(NOW.plusSeconds(5));
        assertThatThrownBy(() -> s.confirm(creditor, NOW)).isInstanceOf(SettlementNotPendingException.class);
    }

    @Test
    void cancelRules() {
        Settlement pending = register(debtor);
        pending.checkCanBeCancelledBy(debtor);
        pending.checkCanBeCancelledBy(creditor);
        assertThatThrownBy(() -> pending.checkCanBeCancelledBy(other))
                .isInstanceOf(SettlementActionNotAllowedException.class);

        Settlement confirmed = register(creditor);
        assertThatThrownBy(() -> confirmed.checkCanBeCancelledBy(debtor))
                .isInstanceOf(SettlementNotPendingException.class);
    }

    private Settlement register(UUID actor) {
        return Settlement.register(eventId, actor, debtor, creditor, 500, UUID.randomUUID(), NOW);
    }
}
