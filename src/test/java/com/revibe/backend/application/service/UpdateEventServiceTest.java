package com.revibe.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.UpdateEventCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.expense.ExpenseRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.event.UpdateEventService;
import com.revibe.backend.domain.exception.EventNotEditableException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.InvalidEventDataException;
import com.revibe.backend.domain.exception.NotEventOrganizerException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UpdateEventServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final UUID ownerId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private GraphOutboxPort outbox;
    @Mock
    private FileStoragePort fileStorage;
    @Mock
    private ExpenseRepositoryPort expenseRepository;

    private UpdateEventService service;

    @BeforeEach
    void setUp() {
        service = new UpdateEventService(eventRepository, participantRepository, outbox, fileStorage, expenseRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void ownerChangesOnlyTheFieldsThatCome() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PUBLIC)));
        when(eventRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.update(command(ownerId, "  Nuevo título  ", null, null));

        assertThat(result.event().getTitle()).isEqualTo("Nuevo título");
        assertThat(result.event().getPlaceName()).isEqualTo("Sala X");
        var captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo(OutboxEventType.EVENT_UPDATED);
    }

    @Test
    void nonOwnerOfPublicEventGetsForbidden() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PUBLIC)));

        assertThatThrownBy(() -> service.update(command(UUID.randomUUID(), "x", null, null)))
                .isInstanceOf(NotEventOrganizerException.class);
        verify(eventRepository, never()).save(any());
    }

    @Test
    void nonOwnerOfPrivateEventGetsNotFound() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PRIVATE)));

        assertThatThrownBy(() -> service.update(command(UUID.randomUUID(), "x", null, null)))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void cancelledEventCannotBeEdited() {
        var cancelled = new Event(eventId, ownerId, "Plan", null, (short) 1, "Sala X", null, null,
                NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)), EventVisibility.PUBLIC, null, null,
                "EUR", EventStatus.CANCELLED, NOW, NOW);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(cancelled));

        assertThatThrownBy(() -> service.update(command(ownerId, "x", null, null)))
                .isInstanceOf(EventNotEditableException.class);
    }

    @Test
    void endBeforeStartWithMergedValuesIsRejected() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PUBLIC)));

        // El evento acaba en NOW+2d: moverlo a empezar en NOW+3d sin tocar el fin no vale
        assertThatThrownBy(() -> service.update(command(ownerId, null, NOW.plus(Duration.ofDays(3)), null)))
                .isInstanceOf(InvalidEventDataException.class);
    }

    @Test
    void maxParticipantsCannotGoBelowAccepted() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PUBLIC)));
        when(participantRepository.countAccepted(eventId)).thenReturn(5L);

        assertThatThrownBy(() -> service.update(command(ownerId, null, null, 3)))
                .isInstanceOf(InvalidEventDataException.class);
    }

    @Test
    void currencyCannotChangeOnceThereAreExpenses() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PUBLIC)));
        when(expenseRepository.existsActiveByEvent(eventId)).thenReturn(true);
        var command = new UpdateEventCommand(eventId, ownerId, null, null, null, null, null, null, null, null, null,
                "USD",
                null, null);

        assertThatThrownBy(() -> service.update(command)).isInstanceOf(InvalidEventDataException.class)
                .hasMessageContaining("moneda");
        verify(eventRepository, never()).save(any());
    }

    @Test
    void sameCurrencyIsFineWithExpenses() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PUBLIC)));
        when(eventRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var command = new UpdateEventCommand(eventId, ownerId, null, null, null, null, null, null, null, null, null,
                "EUR",
                null, null);

        assertThat(service.update(command).event().getCurrency()).isEqualTo("EUR");
        verify(expenseRepository, never()).existsActiveByEvent(any());
    }

    @Test
    void blankTitleIsRejected() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event(EventVisibility.PUBLIC)));

        assertThatThrownBy(() -> service.update(command(ownerId, "   ", null, null)))
                .isInstanceOf(InvalidEventDataException.class);
    }

    private Event event(EventVisibility visibility) {
        return new Event(eventId, ownerId, "Plan", null, (short) 1, "Sala X", new BigDecimal("40.4"),
                new BigDecimal("-3.7"), NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)), visibility, 10,
                null, "EUR", EventStatus.ACTIVE, NOW, NOW);
    }

    private UpdateEventCommand command(UUID userId, String title, Instant startsAt, Integer maxParticipants) {
        return new UpdateEventCommand(eventId, userId, title, null, null, null, null, startsAt, null, null,
                maxParticipants, null, null, null);
    }
}
