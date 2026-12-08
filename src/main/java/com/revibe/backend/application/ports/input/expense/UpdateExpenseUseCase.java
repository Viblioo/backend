package com.revibe.backend.application.ports.input.expense;

public interface UpdateExpenseUseCase {

    ExpenseView update(UpdateExpenseCommand command);
}
