package com.revibe.backend.application.service.settlement;

import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.domain.exception.SettlementNotFoundException;
import com.revibe.backend.domain.model.Settlement;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Una liquidación del evento, o 404 si no existe o es de otro. */
@Component
@RequiredArgsConstructor
public class SettlementLookup {

    private final SettlementRepositoryPort settlementRepository;

    public Settlement require(UUID eventId, UUID settlementId) {
        return settlementRepository.findById(settlementId)
                .filter(s -> s.getEventId().equals(eventId))
                .orElseThrow(SettlementNotFoundException::new);
    }
}
