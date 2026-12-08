package com.revibe.backend.application.service.expense;

import static com.revibe.backend.application.service.expense.TricountFixtures.member;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.expense.GetBalancesQuery;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.BalanceQueryPort;
import com.revibe.backend.application.ports.output.expense.BalanceSnapshot;
import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.Transfer;
import com.revibe.backend.domain.model.UserBalance;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetBalancesServiceTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID gone = UUID.randomUUID();
    private final UUID newcomer = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private BalanceQueryPort balanceQuery;
    @Mock
    private SettlementRepositoryPort settlementRepository;
    @InjectMocks
    private GetBalancesService service;

    @Test
    void includesEveryoneAndSimplifiesDebts() {
        when(access.requireAcceptedMember(eventId, a)).thenReturn(member(eventId, a));
        // A debe 5 a B, B debe 5 a C; "gone" se fue del plan debiendo 3 a C
        when(balanceQuery.load(eventId)).thenReturn(new BalanceSnapshot(1300, 3, List.of(
                new UserBalance(a, 0, 500, 0, 0),
                new UserBalance(b, 500, 500, 0, 0),
                new UserBalance(c, 800, 0, 0, 0),
                new UserBalance(gone, 0, 300, 0, 0))));
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(a, b, c, newcomer));
        when(settlementRepository.findPendingByEvent(eventId)).thenReturn(List.of());

        var summary = service.get(new GetBalancesQuery(eventId, a));

        assertThat(summary.currency()).isEqualTo("EUR");
        assertThat(summary.totalCents()).isEqualTo(1300);
        assertThat(summary.averagePerPersonCents()).isEqualTo(325); // 1300 / 4 aceptados
        assertThat(summary.myBalanceCents()).isEqualTo(-500);
        assertThat(summary.balances()).extracting(UserBalance::userId).contains(gone, newcomer).hasSize(5);
        assertThat(summary.balances().getFirst().userId()).isEqualTo(c);
        assertThat(summary.suggestedTransfers()).containsExactlyInAnyOrder(new Transfer(a, c, 500),
                new Transfer(gone, c, 300));
    }

    @Test
    void emptyTricount() {
        when(access.requireAcceptedMember(eventId, a)).thenReturn(member(eventId, a));
        when(balanceQuery.load(eventId)).thenReturn(new BalanceSnapshot(0, 0, List.of()));
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(a, b));
        when(settlementRepository.findPendingByEvent(eventId)).thenReturn(List.of());

        var summary = service.get(new GetBalancesQuery(eventId, a));

        assertThat(summary.myBalanceCents()).isZero();
        assertThat(summary.balances()).hasSize(2);
        assertThat(summary.suggestedTransfers()).isEmpty();
    }
}
