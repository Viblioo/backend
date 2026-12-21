package com.revibe.backend.application.service.settlement;

import com.revibe.backend.application.ports.input.settlement.ListSettlementsQuery;
import com.revibe.backend.application.ports.input.settlement.ListSettlementsUseCase;
import com.revibe.backend.application.ports.input.settlement.SettlementView;
import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ListSettlementsService implements ListSettlementsUseCase {

    private final EventMemberAccess access;
    private final SettlementRepositoryPort settlementRepository;

    @Override
    @Transactional(readOnly = true)
    public List<SettlementView> list(ListSettlementsQuery query) {
        String currency = access.requireAcceptedMember(query.eventId(), query.viewerId()).event().getCurrency();
        return settlementRepository.findByEvent(query.eventId())
                .stream()
                .map(s -> new SettlementView(s, currency))
                .toList();
    }
}
