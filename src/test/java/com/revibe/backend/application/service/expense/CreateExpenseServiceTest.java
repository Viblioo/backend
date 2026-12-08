package com.revibe.backend.application.service.expense;

import static com.revibe.backend.application.service.expense.TricountFixtures.NOW;
import static com.revibe.backend.application.service.expense.TricountFixtures.TODAY;
import static com.revibe.backend.application.service.expense.TricountFixtures.member;
import static com.revibe.backend.application.service.expense.TricountFixtures.savedExpense;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.expense.CreateExpenseCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.service.chat.ExpenseChatNotifier;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.ClientRequestIdConflictException;
import com.revibe.backend.domain.exception.EventExpensesClosedException;
import com.revibe.backend.domain.exception.InvalidExpenseDataException;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreateExpenseServiceTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID me = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID third = UUID.randomUUID();
    private final UUID requestId = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private ExpenseRepositoryPort expenseRepository;
    @Mock
    private ExpenseChatNotifier chatNotifier;

    private CreateExpenseService service;

    @BeforeEach
    void setUp() {
        service = new CreateExpenseService(access, participantRepository, expenseRepository,
                new ExpenseShareBuilder(), chatNotifier, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void equalWithoutListSplitsBetweenAllAcceptedAndNotifiesChat() {
        givenMember(EventStatus.ACTIVE);
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(me, friend, third));
        when(expenseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.create(command(me, SplitType.EQUAL, 1000, null, null));

        assertThat(result.created()).isTrue();
        assertThat(result.currency()).isEqualTo("EUR");
        Expense saved = result.expense();
        assertThat(saved.getShares()).extracting(ExpenseShare::amountCents).containsExactlyInAnyOrder(334L, 333L, 333L);
        assertThat(saved.getCreatedBy()).isEqualTo(me);
        assertThat(saved.getSpentAt()).isEqualTo(TODAY);
        verify(chatNotifier).expenseAdded(saved, "EUR");
    }

    @Test
    void exactSplitIsKept() {
        givenMember(EventStatus.ACTIVE);
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(me, friend));
        when(expenseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.create(command(me, SplitType.EXACT, 1000, null,
                List.of(new ExpenseShare(me, 200), new ExpenseShare(friend, 800))));

        assertThat(result.expense().getShares()).containsExactlyInAnyOrder(new ExpenseShare(me, 200),
                new ExpenseShare(friend, 800));
    }

    @Test
    void payerMustBeAccepted() {
        givenMember(EventStatus.ACTIVE);
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(me, friend));

        assertThatThrownBy(() -> service.create(command(third, SplitType.EQUAL, 1000, null, null)))
                .isInstanceOf(InvalidExpenseDataException.class);
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void cannotSplitWithSomeoneOutsideThePlan() {
        givenMember(EventStatus.ACTIVE);
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(me, friend));

        assertThatThrownBy(() -> service.create(command(me, SplitType.EQUAL, 1000, List.of(me, third), null)))
                .isInstanceOf(InvalidExpenseDataException.class);
    }

    @Test
    void cancelledEventIsClosed() {
        givenMember(EventStatus.CANCELLED);

        assertThatThrownBy(() -> service.create(command(me, SplitType.EQUAL, 1000, null, null)))
                .isInstanceOf(EventExpensesClosedException.class);
        verifyNoInteractions(expenseRepository, chatNotifier);
    }

    @Test
    void retryReturnsTheExistingOneWithoutSavingOrNotifying() {
        givenMember(EventStatus.ACTIVE);
        Expense existing = savedExpense(eventId, me, me, friend);
        when(expenseRepository.findByClientRequestId(requestId)).thenReturn(Optional.of(existing));

        var result = service.create(command(me, SplitType.EQUAL, 1000, null, null));

        assertThat(result.created()).isFalse();
        assertThat(result.expense()).isSameAs(existing);
        verify(expenseRepository, never()).save(any());
        verifyNoInteractions(chatNotifier);
    }

    @Test
    void requestIdOfSomeoneElseIsAConflict() {
        givenMember(EventStatus.ACTIVE);
        when(expenseRepository.findByClientRequestId(requestId))
                .thenReturn(Optional.of(savedExpense(eventId, friend, friend, me)));

        assertThatThrownBy(() -> service.create(command(me, SplitType.EQUAL, 1000, null, null)))
                .isInstanceOf(ClientRequestIdConflictException.class);
    }

    @Test
    void spentAtFromTheRequestWins() {
        givenMember(EventStatus.ACTIVE);
        when(participantRepository.findAcceptedUserIds(eventId)).thenReturn(Set.of(me));
        when(expenseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var command = new CreateExpenseCommand(eventId, me, requestId, "Taxi", 500, me, TODAY.minusDays(2),
                SplitType.EQUAL, null, null);

        service.create(command);

        var captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(captor.capture());
        assertThat(captor.getValue().getSpentAt()).isEqualTo(TODAY.minusDays(2));
    }

    private void givenMember(EventStatus status) {
        when(access.requireAcceptedMember(eventId, me)).thenReturn(member(eventId, me, ParticipantRole.MEMBER, status));
    }

    private CreateExpenseCommand command(UUID payer, SplitType type, long amount, List<UUID> participants,
            List<ExpenseShare> shares) {
        return new CreateExpenseCommand(eventId, me, requestId, "Reserva terraza", amount, payer, null, type,
                participants, shares);
    }
}
