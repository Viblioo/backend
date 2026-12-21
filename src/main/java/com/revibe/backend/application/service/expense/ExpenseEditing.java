package com.revibe.backend.application.service.expense;

import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.EventExpensesClosedException;
import com.revibe.backend.domain.exception.ExpenseNotEditableException;
import com.revibe.backend.domain.exception.ExpenseNotFoundException;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.Expense;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Comprobaciones comunes de editar y borrar un gasto. */
@Component
@RequiredArgsConstructor
public class ExpenseEditing {

    private final EventMemberAccess access;
    private final ExpenseRepositoryPort expenseRepository;

    /** Participante aceptado, evento no cancelado, gasto del evento sin borrar y que el actor pueda tocarlo. */
    public Editable require(UUID eventId, UUID expenseId, UUID actorId) {
        EventMember member = access.requireAcceptedMember(eventId, actorId);
        if (member.event().getStatus() == EventStatus.CANCELLED) {
            throw new EventExpensesClosedException();
        }
        Expense expense = expenseRepository.findById(expenseId)
                .filter(e -> e.getEventId().equals(eventId) && !e.isDeleted())
                .orElseThrow(ExpenseNotFoundException::new);
        if (!expense.canBeEditedBy(actorId, member.me().isOrganizer())) {
            throw new ExpenseNotEditableException();
        }
        return new Editable(member, expense);
    }

    public record Editable(EventMember member, Expense expense) {
    }
}
