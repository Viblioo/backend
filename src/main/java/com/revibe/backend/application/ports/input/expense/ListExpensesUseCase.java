package com.revibe.backend.application.ports.input.expense;

import java.util.List;

public interface ListExpensesUseCase {

    List<ExpenseView> list(ListExpensesQuery query);
}
