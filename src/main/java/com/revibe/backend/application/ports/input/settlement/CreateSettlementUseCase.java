package com.revibe.backend.application.ports.input.settlement;

public interface CreateSettlementUseCase {

    CreateSettlementResult create(CreateSettlementCommand command);
}
