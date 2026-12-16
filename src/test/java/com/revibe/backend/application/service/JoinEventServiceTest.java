package com.revibe.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.JoinEventCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.service.event.JoinEventService;
import com.revibe.backend.domain.exception.AlreadyParticipantException;
import com.revibe.backend.domain.exception.EventFullException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.EventNotJoinableException;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class JoinEventServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final UUID ownerId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private GraphOutboxPort outboxRepository;

    private JoinEventService service;

    @BeforeEach
    void setUp() {
        service = new JoinEventService(eventRepository, participantRepository, socialGraph, outboxRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void anyoneJoinsAPublicEvent() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, null);
        when(participantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.join(new JoinEventCommand(eventId, userId));

        assertThat(result.status()).isEqualTo(ParticipantStatus.ACCEPTED);
        var outbox = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outbox.capture());
        assertThat(outbox.getValue().getEventType()).isEqualTo(OutboxEventType.EVENT_JOINED);
        assertThat(outbox.getValue().getPayload()).contains(eventId.toString(), userId.toString());
    }

    @Test
    void leftUserRejoinsTheSameRow() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, null);
        givenRow(ParticipantStatus.LEFT);
        when(participantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.join(new JoinEventCommand(eventId, userId));

        var saved = ArgumentCaptor.forClass(EventParticipant.class);
        verify(participantRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ParticipantStatus.ACCEPTED);
        assertThat(saved.getValue().getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void removedUserCannotComeBack() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, null);
        givenRow(ParticipantStatus.REMOVED);
        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(EventNotJoinableException.class);

        // En uno privado, para un expulsado ya no existe
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);
        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
        verify(participantRepository, never()).save(any());
    }

    @Test
    void blockedUserDoesNotSeeTheEvent() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, null);
        when(socialGraph.isBlockedEitherWay(ownerId, userId)).thenReturn(true);

        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
        verify(participantRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void privateEventWithoutInvitationIsNotFound() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);

        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void invitationOpensAPrivateEvent() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);
        givenRow(ParticipantStatus.INVITED);
        when(participantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.join(new JoinEventCommand(eventId, userId)).status())
                .isEqualTo(ParticipantStatus.ACCEPTED);
    }

    @Test
    void friendsOnlyEventRejectsNonFriends() {
        givenEvent(EventVisibility.FRIENDS, EventStatus.ACTIVE, null);

        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(EventNotJoinableException.class);
    }

    @Test
    void cancelledEventCannotBeJoined() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.CANCELLED, null);

        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(EventNotJoinableException.class);
    }

    @Test
    void alreadyAcceptedCannotJoinAgain() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, null);
        givenRow(ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(AlreadyParticipantException.class);
    }

    @Test
    void fullEventRejectsNewParticipants() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, 2);
        when(participantRepository.countAccepted(eventId)).thenReturn(2L);

        assertThatThrownBy(() -> service.join(new JoinEventCommand(eventId, userId)))
                .isInstanceOf(EventFullException.class);
    }

    private void givenEvent(EventVisibility visibility, EventStatus status, Integer maxParticipants) {
        var event = new Event(eventId, ownerId, "Plan", null, (short) 1, "Sala X", null, null,
                NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)), visibility, maxParticipants, null, "EUR",
                status, NOW, NOW);
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
    }

    private void givenRow(ParticipantStatus status) {
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.of(new EventParticipant(
                eventId, userId, ParticipantRole.MEMBER, status, ownerId, null, null, NOW, NOW)));
    }
}
