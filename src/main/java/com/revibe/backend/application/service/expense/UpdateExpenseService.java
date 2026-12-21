package com.revibe.backend.application.service.expense;

import com.revibe.backend.application.ports.input.expense.ExpenseView;
import com.revibe.backend.application.ports.input.expense.UpdateExpenseCommand;
import com.revibe.backend.application.ports.input.expense.UpdateExpenseUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.domain.exception.InvalidExpenseDataException;
import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.ExpenseShare;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateExpenseService implements UpdateExpenseUseCase {

    private final ExpenseEditing editing;
    private final EventParticipantRepositoryPort participantRepository;
    private final ExpenseRepositoryPort expenseRepository;
    private final ExpenseShareBuilder shareBuilder;
    private final Clock clock;

    @Override
    @Transactional
    public ExpenseView update(UpdateExpenseCommand command) {
        var editable = editing.require(command.eventId(), command.expenseId(), command.actorId());
        Expense expense = editable.expense();

        // Además de los aceptados, vale quien ya estaba en el gasto aunque se haya ido: sus deudas siguen
        Set<UUID> accepted = participantRepository.findAcceptedUserIds(command.eventId());
        Set<UUID> allowed = new HashSet<>(accepted);
        expense.getShares().forEach(share -> allowed.add(share.userId()));
        boolean samePayer = expense.getPayerId().equals(command.payerId());
        if (command.payerId() == null || !(accepted.contains(command.payerId()) || samePayer)) {
            throw new InvalidExpenseDataException("payerId", "Quien paga tiene que ser participante del plan");
        }
        List<ExpenseShare> shares = shareBuilder.build(command.splitType(), command.amountCents(),
                command.participantIds(), command.shares(), allowed, accepted);

        Instant now = Instant.now(clock);
        LocalDate spentAt = command.spentAt() != null ? command.spentAt() : expense.getSpentAt();
        expense.update(command.payerId(), command.description(), command.amountCents(), command.splitType(),
                spentAt, shares, now);

        Expense saved = expenseRepository.save(expense);
        log.info("Gasto {} del evento {} actualizado por {}", saved.getId(), command.eventId(), command.actorId());
        return new ExpenseView(saved, editable.member().event().getCurrency(), true);
    }
}
