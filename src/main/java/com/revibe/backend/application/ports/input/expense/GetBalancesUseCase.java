package com.revibe.backend.application.ports.input.expense;

public interface GetBalancesUseCase {

    BalanceSummary get(GetBalancesQuery query);
}
