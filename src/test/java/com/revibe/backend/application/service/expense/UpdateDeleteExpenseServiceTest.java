package com.revibe.backend.application.service.expense;

import static com.revibe.backend.application.service.expense.TricountFixtures.NOW;
import static com.revibe.backend.application.service.expense.TricountFixtures.member;
import static com.revibe.backend.application.service.expense.TricountFixtures.savedExpense;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.expense.DeleteExpenseCommand;
import com.revibe.backend.application.ports.input.expense.UpdateExpenseCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.service.chat.ExpenseChatNotifier;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.ExpenseNotEditableException;
import com.revibe.backend.domain.exception.ExpenseNotFoundException;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.ExpenseShare;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.SplitType;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UpdateDeleteExpenseServiceTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID payer = UUID.randomUUID();
    private final UUID leftAlready = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private ExpenseRepositoryPort expenseRepository;
    @Mock
    private ExpenseChatNotifier chatNotifier;

    private UpdateExpenseService updateService;
    private DeleteExpenseService deleteService;
    private Expense expense;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC);
        ExpenseEditing editing = new ExpenseEditing(access, expenseRepository);
        updateService = new UpdateExpenseService(editing, participantRepository, expenseRepository,
                new ExpenseShareBuilder(), clock);
        deleteService = new DeleteExpenseService(editing, expenseRepository, chatNotifier, clock);
        // Gasto de payer repartido con alguien que ya se ha ido del plan
        expense = savedExpense(eventId, payer, payer, leftAlready);
    }

    @Test
    void payerCanEditAndKeepSomeoneWhoLeft() {
        when(access.requireAcceptedMember(eventId, payer)).thenReturn(member(eventId, payer));
        when(expenseRepository.findById(expense.getId())).thenReturn(Optional.of(expense));
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(payer));
        when(expenseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var view = updateService.update(new UpdateExpenseCommand(eventId, expense.getId(), payer, "Cena y copas",
                4000, payer, null, SplitType.EXACT, null,
                List.of(new ExpenseShare(payer, 1000), new ExpenseShare(leftAlready, 3000))));

        assertThat(view.expense().getAmountCents()).isEqualTo(4000);
        assertThat(view.expense().getDescription()).isEqualTo("Cena y copas");
        assertThat(view.expense().getSpentAt()).isEqualTo(expense.getSpentAt());
        assertThat(view.canEdit()).isTrue();
    }

    @Test
    void someoneElseCannotEdit() {
        when(access.requireAcceptedMember(eventId, stranger)).thenReturn(member(eventId, stranger));
        when(expenseRepository.findById(expense.getId())).thenReturn(Optional.of(expense));

        assertThatThrownBy(() -> deleteService.delete(new DeleteExpenseCommand(eventId, expense.getId(), stranger)))
                .isInstanceOf(ExpenseNotEditableException.class);
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void organizerCanDeleteAndChatIsNotified() {
        when(access.requireAcceptedMember(eventId, stranger))
                .thenReturn(member(eventId, stranger, ParticipantRole.ADMIN, EventStatus.ACTIVE));
        when(expenseRepository.findById(expense.getId())).thenReturn(Optional.of(expense));

        deleteService.delete(new DeleteExpenseCommand(eventId, expense.getId(), stranger));

        assertThat(expense.isDeleted()).isTrue();
        verify(expenseRepository).save(expense);
        verify(chatNotifier).expenseDeleted(expense, stranger);
    }

    @Test
    void deletedOrFromAnotherEventIsNotFound() {
        when(access.requireAcceptedMember(eventId, payer)).thenReturn(member(eventId, payer));
        expense.delete(NOW);
        when(expenseRepository.findById(expense.getId())).thenReturn(Optional.of(expense));

        assertThatThrownBy(() -> deleteService.delete(new DeleteExpenseCommand(eventId, expense.getId(), payer)))
                .isInstanceOf(ExpenseNotFoundException.class);

        Expense other = savedExpense(UUID.randomUUID(), payer, payer, leftAlready);
        when(expenseRepository.findById(other.getId())).thenReturn(Optional.of(other));
        assertThatThrownBy(() -> deleteService.delete(new DeleteExpenseCommand(eventId, other.getId(), payer)))
                .isInstanceOf(ExpenseNotFoundException.class);
    }
}
