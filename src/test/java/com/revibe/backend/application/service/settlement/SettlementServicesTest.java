package com.revibe.backend.application.service.settlement;

import static com.revibe.backend.application.service.expense.TricountFixtures.NOW;
import static com.revibe.backend.application.service.expense.TricountFixtures.member;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.settlement.CancelSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.ConfirmSettlementCommand;
import com.revibe.backend.application.ports.input.settlement.CreateSettlementCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.expense.SettlementRepositoryPort;
import com.revibe.backend.application.service.chat.ExpenseChatNotifier;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.InvalidSettlementException;
import com.revibe.backend.domain.exception.SettlementActionNotAllowedException;
import com.revibe.backend.domain.exception.SettlementNotFoundException;
import com.revibe.backend.domain.exception.SettlementNotPendingException;
import com.revibe.backend.domain.model.Settlement;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SettlementServicesTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID debtor = UUID.randomUUID();
    private final UUID creditor = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private SettlementRepositoryPort settlementRepository;
    @Mock
    private ExpenseChatNotifier chatNotifier;

    private CreateSettlementService createService;
    private ConfirmSettlementService confirmService;
    private CancelSettlementService cancelService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        SettlementLookup lookup = new SettlementLookup(settlementRepository);
        createService = new CreateSettlementService(access, participantRepository, settlementRepository,
                chatNotifier, clock);
        confirmService = new ConfirmSettlementService(access, lookup, settlementRepository, chatNotifier, clock);
        cancelService = new CancelSettlementService(access, lookup, settlementRepository);
    }

    @Test
    void debtorRegistersPendingPaymentWithoutChatMessage() {
        when(access.requireAcceptedMember(eventId, debtor)).thenReturn(member(eventId, debtor));
        when(participantRepository.hasBeenMember(eventId, creditor)).thenReturn(true);
        when(settlementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = createService.create(command(debtor));

        assertThat(result.created()).isTrue();
        assertThat(result.settlement().isPending()).isTrue();
        verifyNoInteractions(chatNotifier);
    }

    @Test
    void creditorRegistersConfirmedPaymentFromSomeoneWhoLeft() {
        when(access.requireAcceptedMember(eventId, creditor)).thenReturn(member(eventId, creditor));
        when(participantRepository.hasBeenMember(eventId, debtor)).thenReturn(true); // está LEFT
        when(settlementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = createService.create(command(creditor));

        assertThat(result.settlement().isPending()).isFalse();
        verify(chatNotifier).settlementConfirmed(result.settlement(), "EUR");
    }

    @Test
    void otherPersonMustHaveBeenInThePlan() {
        when(access.requireAcceptedMember(eventId, debtor)).thenReturn(member(eventId, debtor));
        when(participantRepository.hasBeenMember(eventId, creditor)).thenReturn(false);

        assertThatThrownBy(() -> createService.create(command(debtor)))
                .isInstanceOf(InvalidSettlementException.class);
        verify(settlementRepository, never()).save(any());
    }

    @Test
    void confirmByCreditorNotifiesChat() {
        Settlement pending = pending();
        when(access.requireAcceptedMember(eventId, creditor)).thenReturn(member(eventId, creditor));
        when(settlementRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(settlementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var view = confirmService.confirm(new ConfirmSettlementCommand(eventId, pending.getId(), creditor));

        assertThat(view.settlement().isPending()).isFalse();
        verify(chatNotifier).settlementConfirmed(any(), eq("EUR"));
    }

    @Test
    void debtorCannotConfirm() {
        Settlement pending = pending();
        when(access.requireAcceptedMember(eventId, debtor)).thenReturn(member(eventId, debtor));
        when(settlementRepository.findById(pending.getId())).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> confirmService.confirm(new ConfirmSettlementCommand(eventId, pending.getId(), debtor)))
                .isInstanceOf(SettlementActionNotAllowedException.class);
    }

    @Test
    void cancelPendingDeletesItButConfirmedIsKept() {
        Settlement pending = pending();
        when(settlementRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
        cancelService.cancel(new CancelSettlementCommand(eventId, pending.getId(), creditor));
        verify(settlementRepository).delete(pending);

        pending.confirm(creditor, NOW);
        assertThatThrownBy(() -> cancelService.cancel(new CancelSettlementCommand(eventId, pending.getId(), debtor)))
                .isInstanceOf(SettlementNotPendingException.class);
    }

    @Test
    void settlementOfAnotherEventIsNotFound() {
        Settlement other = new Settlement(UUID.randomUUID(), UUID.randomUUID(), debtor, creditor, 500, null,
                UUID.randomUUID(), NOW);
        when(settlementRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> cancelService.cancel(new CancelSettlementCommand(eventId, other.getId(), debtor)))
                .isInstanceOf(SettlementNotFoundException.class);
    }

    private Settlement pending() {
        return new Settlement(UUID.randomUUID(), eventId, debtor, creditor, 500, null, UUID.randomUUID(), NOW);
    }

    private CreateSettlementCommand command(UUID actor) {
        return new CreateSettlementCommand(eventId, actor, UUID.randomUUID(), debtor, creditor, 500);
    }
}
