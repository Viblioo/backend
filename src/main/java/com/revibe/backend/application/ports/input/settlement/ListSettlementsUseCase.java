package com.revibe.backend.application.ports.input.settlement;

import java.util.List;

public interface ListSettlementsUseCase {

    List<SettlementView> list(ListSettlementsQuery query);
}
