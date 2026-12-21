package com.revibe.backend.application.service.settlement;

import com.revibe.backend.application.ports.input.settlement.CancelSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.CancelSettlementUseCase;
import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.Settlement;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cancelar (quien paga) o rechazar (quien cobra) un pago pendiente. Nunca contó en el balance: se borra. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CancelSettlementService implements CancelSettlementUseCase {

    private final EventMemberAccess access;
    private final SettlementLookup lookup;
    private final SettlementRepositoryPort settlementRepository;

    @Override
    @Transactional
    public void cancel(CancelSettlementCommand command) {
        access.requireAccepted(command.eventId(), command.actorId());
        Settlement settlement = lookup.require(command.eventId(), command.settlementId());

        settlement.checkCanBeCancelledBy(command.actorId());
        settlementRepository.delete(settlement);
        log.info("Pago {} del evento {} cancelado por {}", command.settlementId(), command.eventId(),
                command.actorId());
    }
}
