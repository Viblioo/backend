package com.revibe.backend.application.service.expense;

import com.revibe.backend.application.ports.input.expense.BalanceSummary;
import com.revibe.backend.application.ports.input.expense.GetBalancesQuery;
import com.revibe.backend.application.ports.input.expense.GetBalancesUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.BalanceQueryPort;
import com.revibe.backend.application.ports.output.expense.BalanceSnapshot;
import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.DebtSimplifier;
import com.revibe.backend.domain.model.UserBalance;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetBalancesService implements GetBalancesUseCase {

    private final EventMemberAccess access;
    private final EventParticipantRepositoryPort participantRepository;
    private final BalanceQueryPort balanceQuery;
    private final SettlementRepositoryPort settlementRepository;

    @Override
    @Transactional(readOnly = true)
    public BalanceSummary get(GetBalancesQuery query) {
        EventMember member = access.requireAcceptedMember(query.eventId(), query.viewerId());
        BalanceSnapshot snapshot = balanceQuery.load(query.eventId());
        Set<UUID> accepted = participantRepository.findAcceptedUserIds(query.eventId());

        // Los que tienen movimientos (sigan o no en el plan) + los aceptados que aún no tienen ninguno, a 0
        Map<UUID, UserBalance> byUser = new LinkedHashMap<>();
        snapshot.balances().forEach(b -> byUser.put(b.userId(), b));
        accepted.forEach(userId -> byUser.putIfAbsent(userId, UserBalance.empty(userId)));
        List<UserBalance> balances = byUser.values()
                .stream()
                .sorted(Comparator.comparingLong(UserBalance::balanceCents)
                        .reversed()
                        .thenComparing(UserBalance::userId))
                .toList();

        long myBalance = byUser.getOrDefault(query.viewerId(), UserBalance.empty(query.viewerId())).balanceCents();
        long average = accepted.isEmpty() ? 0 : Math.round((double) snapshot.totalCents() / accepted.size());

        return new BalanceSummary(member.event().getCurrency(), snapshot.totalCents(), snapshot.expenseCount(),
                average, myBalance, balances, DebtSimplifier.simplify(balances),
                settlementRepository.findPendingByEvent(query.eventId()));
    }
}
