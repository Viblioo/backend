package com.revibe.backend.application.service.settlement;

import com.revibe.backend.application.ports.input.settlement.ConfirmSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.ConfirmSettlementUseCase;
import com.revibe.backend.application.ports.input.settlement.SettlementView;
import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.application.service.chat.ExpenseChatNotifier;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.Settlement;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConfirmSettlementService implements ConfirmSettlementUseCase {

    private final EventMemberAccess access;
    private final SettlementLookup lookup;
    private final SettlementRepositoryPort settlementRepository;
    private final ExpenseChatNotifier chatNotifier;
    private final Clock clock;

    @Override
    @Transactional
    public SettlementView confirm(ConfirmSettlementCommand command) {
        EventMember member = access.requireAcceptedMember(command.eventId(), command.actorId());
        Settlement settlement = lookup.require(command.eventId(), command.settlementId());

        settlement.confirm(command.actorId(), Instant.now(clock));
        Settlement saved = settlementRepository.save(settlement);
        chatNotifier.settlementConfirmed(saved, member.event().getCurrency());
        log.info("Pago {} del evento {} confirmado por {}", saved.getId(), command.eventId(), command.actorId());
        return new SettlementView(saved, member.event().getCurrency());
    }
}
