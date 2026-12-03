package com.revibe.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.LeaveEventCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.service.event.LeaveEventService;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.NotParticipantException;
import com.revibe.backend.domain.exception.OwnerCannotLeaveException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LeaveEventServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final UUID ownerId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private GraphOutboxPort outboxRepository;

    private LeaveEventService service;

    @BeforeEach
    void setUp() {
        service = new LeaveEventService(eventRepository, participantRepository, outboxRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @ParameterizedTest
    @EnumSource(value = ParticipantStatus.class, names = {"ACCEPTED", "REQUESTED"})
    void participantLeavesAndOutboxIsSaved(ParticipantStatus status) {
        givenUpcomingEvent(EventStatus.ACTIVE);
        givenRow(ParticipantRole.MEMBER, status);
        when(participantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.leave(new LeaveEventCommand(eventId, userId));

        assertThat(result.eventId()).isEqualTo(eventId);
        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.status()).isEqualTo(ParticipantStatus.LEFT);

        var saved = ArgumentCaptor.forClass(EventParticipant.class);
        verify(participantRepository).save(saved.capture());
        assertThat(saved.getValue().getUpdatedAt()).isEqualTo(NOW);

        var outbox = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outbox.capture());
        assertThat(outbox.getValue().getEventType()).isEqualTo(OutboxEventType.EVENT_LEFT);
        assertThat(outbox.getValue().getPayload()).contains(eventId.toString(), userId.toString());
    }

    @Test
    void unknownEventIsNotFound() {
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.leave(new LeaveEventCommand(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
        verifyNothingSaved();
    }

    @Test
    void cancelledEventCanBeLeft() {
        givenUpcomingEvent(EventStatus.CANCELLED);
        assertLeaves();
    }

    @Test
    void cancelledAndFinishedEventCanBeLeft() {
        givenEvent(EventStatus.CANCELLED, NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(1)));
        assertLeaves();
    }

    @Test
    void finishedEventCanBeLeft() {
        givenEvent(EventStatus.ACTIVE, NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(1)));
        assertLeaves();
    }

    @Test
    void startedEventCanBeLeft() {
        givenEvent(EventStatus.ACTIVE, NOW.minus(Duration.ofHours(1)), NOW.plus(Duration.ofHours(2)));
        assertLeaves();
    }

    @Test
    void upcomingEventCanBeLeft() {
        givenEvent(EventStatus.ACTIVE, NOW.plus(Duration.ofHours(1)), NOW.plus(Duration.ofHours(4)));
        assertLeaves();
    }

    private void assertLeaves() {
        givenRow(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);
        when(participantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.leave(new LeaveEventCommand(eventId, userId)).status())
                .isEqualTo(ParticipantStatus.LEFT);
        verify(outboxRepository).save(any());
    }

    @Test
    void userWithoutRowIsNotParticipant() {
        givenUpcomingEvent(EventStatus.ACTIVE);
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.leave(new LeaveEventCommand(eventId, userId)))
                .isInstanceOf(NotParticipantException.class);
        verifyNothingSaved();
    }

    @Test
    void ownerCannotLeave() {
        givenUpcomingEvent(EventStatus.ACTIVE);
        givenRow(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> service.leave(new LeaveEventCommand(eventId, userId)))
                .isInstanceOf(OwnerCannotLeaveException.class);
        verifyNothingSaved();
    }

    @ParameterizedTest
    @EnumSource(value = ParticipantStatus.class, names = {"LEFT", "INVITED", "DECLINED"})
    void cannotLeaveFromANonActiveStatus(ParticipantStatus status) {
        givenUpcomingEvent(EventStatus.ACTIVE);
        givenRow(ParticipantRole.MEMBER, status);

        assertThatThrownBy(() -> service.leave(new LeaveEventCommand(eventId, userId)))
                .isInstanceOf(NotParticipantException.class);
        verifyNothingSaved();
    }

    private void verifyNothingSaved() {
        verify(participantRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    private void givenUpcomingEvent(EventStatus status) {
        givenEvent(status, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
    }

    private void givenEvent(EventStatus status, Instant startsAt, Instant endsAt) {
        var event = new Event(eventId, ownerId, "Plan", null, (short) 1, "Sala X", null, null, startsAt, endsAt,
                EventVisibility.PUBLIC, null, null, "EUR", status, NOW, NOW);
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
    }

    private void givenRow(ParticipantRole role, ParticipantStatus status) {
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.of(new EventParticipant(
                eventId, userId, role, status, null, null, null, NOW, NOW)));
    }
}
