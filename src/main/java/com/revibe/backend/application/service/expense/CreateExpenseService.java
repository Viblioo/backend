package com.revibe.backend.application.service.expense;

import com.revibe.backend.application.ports.input.expense.CreateExpenseCommand;
import com.revibe.backend.application.ports.input.expense.CreateExpenseResult;
import com.revibe.backend.application.ports.input.expense.CreateExpenseUseCase;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.service.chat.ExpenseChatNotifier;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.ClientRequestIdConflictException;
import com.revibe.backend.domain.exception.EventExpensesClosedException;
import com.revibe.backend.domain.exception.InvalidExpenseDataException;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.ExpenseShare;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateExpenseService implements CreateExpenseUseCase {

    private final EventMemberAccess access;
    private final EventParticipantRepositoryPort participantRepository;
    private final ExpenseRepositoryPort expenseRepository;
    private final ExpenseShareBuilder shareBuilder;
    private final ExpenseChatNotifier chatNotifier;
    private final Clock clock;

    @Override
    @Transactional
    public CreateExpenseResult create(CreateExpenseCommand command) {
        EventMember member = access.requireAcceptedMember(command.eventId(), command.actorId());
        String currency = member.event().getCurrency();
        if (member.event().getStatus() == EventStatus.CANCELLED) {
            throw new EventExpensesClosedException();
        }

        // Reintento del cliente: se devuelve el que ya estaba, sin guardar ni avisar otra vez
        Optional<Expense> previous = expenseRepository.findByClientRequestId(command.clientRequestId());
        if (previous.isPresent()) {
            Expense existing = previous.get();
            if (!existing.getEventId().equals(command.eventId())
                    || !existing.getCreatedBy().equals(command.actorId())) {
                throw new ClientRequestIdConflictException();
            }
            log.debug("Gasto {} repetido (mismo clientRequestId): se devuelve el existente", existing.getId());
            return new CreateExpenseResult(existing, currency, false);
        }

        Set<UUID> accepted = participantRepository.findAcceptedUserIds(command.eventId());
        if (command.payerId() == null || !accepted.contains(command.payerId())) {
            throw new InvalidExpenseDataException("payerId", "Quien paga tiene que ser participante del plan");
        }
        List<ExpenseShare> shares = shareBuilder.build(command.splitType(), command.amountCents(),
                command.participantIds(), command.shares(), accepted, accepted);

        Instant now = Instant.now(clock);
        LocalDate spentAt = command.spentAt() != null ? command.spentAt() : LocalDate.now(clock);
        Expense expense = Expense.create(command.eventId(), command.payerId(), command.actorId(),
                command.description(), command.amountCents(), command.splitType(), spentAt,
                command.clientRequestId(), shares, now);

        Expense saved = expenseRepository.save(expense);
        chatNotifier.expenseAdded(saved, currency);
        log.info("Gasto {} creado en el evento {} por {} ({} céntimos)", saved.getId(), saved.getEventId(),
                command.actorId(), saved.getAmountCents());
        return new CreateExpenseResult(saved, currency, true);
    }
}
