package com.revibe.backend.application.service.expense;

import com.revibe.backend.application.ports.input.expense.DeleteExpenseCommand;
import com.revibe.backend.application.ports.input.expense.DeleteExpenseUseCase;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.service.chat.ExpenseChatNotifier;
import com.revibe.backend.domain.model.Expense;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DeleteExpenseService implements DeleteExpenseUseCase {

    private final ExpenseEditing editing;
    private final ExpenseRepositoryPort expenseRepository;
    private final ExpenseChatNotifier chatNotifier;
    private final Clock clock;

    @Override
    @Transactional
    public void delete(DeleteExpenseCommand command) {
        Expense expense = editing.require(command.eventId(), command.expenseId(), command.actorId()).expense();

        expense.delete(Instant.now(clock));
        expenseRepository.save(expense);
        chatNotifier.expenseDeleted(expense, command.actorId());
    }
}
