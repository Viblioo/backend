package com.revibe.backend.application.ports.input.expense;

public interface CreateExpenseUseCase {

    CreateExpenseResult create(CreateExpenseCommand command);
}
