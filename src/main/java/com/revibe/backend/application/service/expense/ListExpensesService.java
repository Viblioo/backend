package com.revibe.backend.application.service.expense;

import com.revibe.backend.application.ports.input.expense.ExpenseView;
import com.revibe.backend.application.ports.input.expense.ListExpensesQuery;
import com.revibe.backend.application.ports.input.expense.ListExpensesUseCase;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ListExpensesService implements ListExpensesUseCase {

    private final EventMemberAccess access;
    private final ExpenseRepositoryPort expenseRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ExpenseView> list(ListExpensesQuery query) {
        EventMember member = access.requireAcceptedMember(query.eventId(), query.viewerId());
        String currency = member.event().getCurrency();
        boolean organizer = member.me().isOrganizer();

        return expenseRepository.findActiveByEvent(query.eventId())
                .stream()
                .map(e -> new ExpenseView(e, currency, e.canBeEditedBy(query.viewerId(), organizer)))
                .toList();
    }
}
