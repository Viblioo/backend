package com.revibe.backend.application.ports.input.settlement;

public interface ConfirmSettlementUseCase {

    SettlementView confirm(ConfirmSettlementCommand command);
}
