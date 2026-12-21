package com.revibe.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.event.GetEventService;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetEventServiceTest {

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
    private FileStoragePort fileStorage;

    private GetEventService service;

    @BeforeEach
    void setUp() {
        service = new GetEventService(eventRepository, participantRepository, socialGraph, fileStorage);
    }

    @Test
    void unknownEventIsNotFound() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(new GetEventQuery(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void anyoneSeesAPublicEvent() {
        var event = givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, "covers/plan.jpg");
        when(fileStorage.getUrl("covers/plan.jpg")).thenReturn("https://cdn.revibe.test/covers/plan.jpg");

        var result = service.get(new GetEventQuery(eventId, userId));

        assertThat(result.event()).isSameAs(event);
        // Nunca la key en bruto: la URL que da el almacenamiento
        assertThat(result.coverUrl()).isEqualTo("https://cdn.revibe.test/covers/plan.jpg");
    }

    @Test
    void ownerSeesTheirPrivateEventWithoutCheckingTheGraph() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);

        var result = service.get(new GetEventQuery(eventId, ownerId));

        assertThat(result.event().getId()).isEqualTo(eventId);
        verifyNoInteractions(socialGraph);
        assertThat(result.coverUrl()).isNull();
    }

    @Test
    void blockedUserDoesNotSeeAPublicEvent() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, null);
        when(socialGraph.isBlockedEitherWay(ownerId, userId)).thenReturn(true);

        assertThatThrownBy(() -> service.get(new GetEventQuery(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void blockedUserDoesNotSeeTheEventEvenIfInvited() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);
        when(socialGraph.isBlockedEitherWay(ownerId, userId)).thenReturn(true);

        assertThatThrownBy(() -> service.get(new GetEventQuery(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
        // La fila del que mira se lee antes de la visibilidad, pero no se cuenta nada si no puede verlo
        verify(participantRepository, never()).countByStatus(any(), any());
    }

    @Test
    void friendSeesAFriendsEvent() {
        givenEvent(EventVisibility.FRIENDS, EventStatus.ACTIVE, null);
        when(socialGraph.areFriends(ownerId, userId)).thenReturn(true);

        assertThat(service.get(new GetEventQuery(eventId, userId)).event().getId()).isEqualTo(eventId);
    }

    @Test
    void nonFriendWithoutRelationDoesNotSeeAFriendsEvent() {
        givenEvent(EventVisibility.FRIENDS, EventStatus.ACTIVE, null);

        assertThatThrownBy(() -> service.get(new GetEventQuery(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void invitedNonFriendSeesAFriendsEvent() {
        givenEvent(EventVisibility.FRIENDS, EventStatus.ACTIVE, null);
        givenRow(ParticipantStatus.INVITED);

        assertThat(service.get(new GetEventQuery(eventId, userId)).event().getId()).isEqualTo(eventId);
    }

    @Test
    void privateEventWithoutRelationIsNotFoundEvenForFriends() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);

        assertThatThrownBy(() -> service.get(new GetEventQuery(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void invitedUserSeesAPrivateEvent() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);
        givenRow(ParticipantStatus.INVITED);

        assertThat(service.get(new GetEventQuery(eventId, userId)).event().getId()).isEqualTo(eventId);
    }

    @Test
    void removedUserNoLongerSeesAPrivateEvent() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, null);
        givenRow(ParticipantStatus.REMOVED);

        assertThatThrownBy(() -> service.get(new GetEventQuery(eventId, userId)))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void cancelledEventIsStillVisible() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.CANCELLED, null);

        assertThat(service.get(new GetEventQuery(eventId, userId)).event().getStatus())
                .isEqualTo(EventStatus.CANCELLED);
    }

    @Test
    void toStringDoesNotLeakTheCoverUrl() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, "covers/x.jpg");
        when(fileStorage.getUrl("covers/x.jpg")).thenReturn("https://cdn/x.jpg?signature=secreto");

        var result = service.get(new GetEventQuery(eventId, userId));

        assertThat(result.toString()).doesNotContain("signature").contains(eventId.toString());
    }

    private Event givenEvent(EventVisibility visibility, EventStatus status, String coverKey) {
        var event = new Event(eventId, ownerId, "Plan", null, (short) 1, "Sala X", null, null,
                NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)), visibility, null, coverKey, "EUR",
                status, NOW, NOW);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        return event;
    }

    private void givenRow(ParticipantStatus status) {
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.of(new EventParticipant(
                eventId, userId, ParticipantRole.MEMBER, status, ownerId, null, null, NOW, NOW)));
    }
}
