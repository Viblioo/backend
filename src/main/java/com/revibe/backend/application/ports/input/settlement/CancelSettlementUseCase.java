package com.revibe.backend.application.ports.input.settlement;

public interface CancelSettlementUseCase {

    void cancel(CancelSettlementCommand command);
}
