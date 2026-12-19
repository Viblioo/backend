package com.revibe.backend.application.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.event.InviteParticipantCommand;
import com.revibe.backend.application.ports.input.event.InviteSkipReason;
import com.revibe.backend.application.ports.input.event.SkippedInvite;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.EventNotJoinableException;
import com.revibe.backend.domain.exception.NotEventOrganizerException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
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
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class InviteParticipantServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    private final UUID eventId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();
    private final UUID friendId = UUID.randomUUID();

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private ApplicationEventPublisher events;

    private InviteParticipantService service;

    @BeforeEach
    void setUp() {
        service = new InviteParticipantService(eventRepository, participantRepository, userQuery, socialGraph,
                events, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void invitesAFriendWithANewRow() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, NOW.plusSeconds(3600));
        givenInviter(ownerId, ParticipantRole.OWNER);
        givenActive(friendId);
        when(socialGraph.areFriends(ownerId, friendId)).thenReturn(true);

        var result = service.invite(new InviteParticipantCommand(eventId, ownerId, Set.of(friendId)));

        assertThat(result.invited()).containsExactly(friendId);
        assertThat(result.skipped()).isEmpty();
        var saved = ArgumentCaptor.forClass(EventParticipant.class);
        verify(participantRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ParticipantStatus.INVITED);
        assertThat(saved.getValue().getInvitedBy()).isEqualTo(ownerId);
        verify(events).publishEvent(NotificationRequest
                .of(NotificationType.EVENT_INVITE, friendId, ownerId, NotificationEntityType.EVENT, eventId)
                .with(NotificationRequest.DATA_EVENT_TITLE, "Rooftop"));
    }

    @Test
    void reinvitesSomeoneWhoLeftOnTheSameRow() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, NOW.plusSeconds(3600));
        givenInviter(ownerId, ParticipantRole.OWNER);
        givenActive(friendId);
        when(socialGraph.areFriends(ownerId, friendId)).thenReturn(true);
        var row = new EventParticipant(eventId, friendId, ParticipantRole.MEMBER, ParticipantStatus.LEFT, null, null,
                null, NOW, NOW);
        when(participantRepository.findByEventAndUser(eventId, friendId)).thenReturn(Optional.of(row));

        var result = service.invite(new InviteParticipantCommand(eventId, ownerId, Set.of(friendId)));

        assertThat(result.invited()).containsExactly(friendId);
        verify(participantRepository).save(row);
        assertThat(row.getStatus()).isEqualTo(ParticipantStatus.INVITED);
    }

    @Test
    void onlyAnOrganizerBringsBackSomeoneWhoWasRemoved() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, NOW.plusSeconds(3600));
        UUID memberId = UUID.randomUUID();
        givenInviter(memberId, ParticipantRole.MEMBER);
        givenInviter(ownerId, ParticipantRole.OWNER);
        givenActive(friendId);
        when(socialGraph.areFriends(any(), any())).thenReturn(true);
        var row = new EventParticipant(eventId, friendId, ParticipantRole.MEMBER, ParticipantStatus.REMOVED, null,
                null, null, NOW, NOW);
        when(participantRepository.findByEventAndUser(eventId, friendId)).thenReturn(Optional.of(row));

        assertThat(service.invite(new InviteParticipantCommand(eventId, memberId, Set.of(friendId))).skipped())
                .containsExactly(new SkippedInvite(friendId, InviteSkipReason.REMOVED));
        assertThat(service.invite(new InviteParticipantCommand(eventId, ownerId, Set.of(friendId))).invited())
                .containsExactly(friendId);
        assertThat(row.getStatus()).isEqualTo(ParticipantStatus.INVITED);
    }

    @Test
    void reportsWhyEachUserWasSkipped() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, NOW.plusSeconds(3600));
        givenInviter(ownerId, ParticipantRole.OWNER);
        UUID inactive = UUID.randomUUID();
        UUID blocked = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        UUID alreadyIn = UUID.randomUUID();
        UUID alreadyInvited = UUID.randomUUID();
        when(userQuery.findActiveByIds(anyCollection())).thenReturn(List.of(user(blocked), user(stranger),
                user(alreadyIn), user(alreadyInvited)));
        lenient().when(socialGraph.isBlockedEitherWay(ownerId, blocked)).thenReturn(true);
        lenient().when(socialGraph.areFriends(any(), any())).thenReturn(true);
        lenient().when(socialGraph.areFriends(ownerId, stranger)).thenReturn(false);
        lenient().when(participantRepository.findByEventAndUser(eventId, alreadyIn))
                .thenReturn(Optional.of(
                        new EventParticipant(eventId, alreadyIn, ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED,
                                null,
                                null, null, NOW, NOW)));
        lenient().when(participantRepository.findByEventAndUser(eventId, alreadyInvited))
                .thenReturn(Optional.of(
                        new EventParticipant(eventId, alreadyInvited, ParticipantRole.MEMBER, ParticipantStatus.INVITED,
                                ownerId, null, null, NOW, NOW)));

        var ids = new LinkedHashSet<>(List.of(ownerId, inactive, blocked, stranger, alreadyIn, alreadyInvited));
        var result = service.invite(new InviteParticipantCommand(eventId, ownerId, ids));

        assertThat(result.invited()).isEmpty();
        assertThat(result.skipped()).containsExactly(
                new SkippedInvite(ownerId, InviteSkipReason.SELF),
                new SkippedInvite(inactive, InviteSkipReason.NOT_AVAILABLE),
                new SkippedInvite(blocked, InviteSkipReason.NOT_AVAILABLE),
                new SkippedInvite(stranger, InviteSkipReason.NOT_FRIEND),
                new SkippedInvite(alreadyIn, InviteSkipReason.ALREADY_PARTICIPANT),
                new SkippedInvite(alreadyInvited, InviteSkipReason.ALREADY_INVITED));
        verifyNoInteractions(events);
        verify(participantRepository, never()).save(any());
    }

    @Test
    void aMemberCannotInviteToAPrivateEvent() {
        givenEvent(EventVisibility.PRIVATE, EventStatus.ACTIVE, NOW.plusSeconds(3600));
        UUID memberId = UUID.randomUUID();
        givenInviter(memberId, ParticipantRole.MEMBER);

        assertThatThrownBy(() -> service.invite(new InviteParticipantCommand(eventId, memberId, Set.of(friendId))))
                .isInstanceOf(NotEventOrganizerException.class);
    }

    @Test
    void someoneWhoIsNotInCannotInvite() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, NOW.plusSeconds(3600));
        UUID outsider = UUID.randomUUID();
        when(participantRepository.findByEventAndUser(eventId, outsider)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.invite(new InviteParticipantCommand(eventId, outsider, Set.of(friendId))))
                .isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    void cannotInviteToACancelledOrStartedEvent() {
        givenEvent(EventVisibility.PUBLIC, EventStatus.CANCELLED, NOW.plusSeconds(3600));
        givenInviter(ownerId, ParticipantRole.OWNER);
        assertThatThrownBy(() -> service.invite(new InviteParticipantCommand(eventId, ownerId, Set.of(friendId))))
                .isInstanceOf(EventNotJoinableException.class);

        givenEvent(EventVisibility.PUBLIC, EventStatus.ACTIVE, NOW.minusSeconds(60));
        assertThatThrownBy(() -> service.invite(new InviteParticipantCommand(eventId, ownerId, Set.of(friendId))))
                .isInstanceOf(EventNotJoinableException.class);
    }

    private void givenEvent(EventVisibility visibility, EventStatus status, Instant startsAt) {
        Event event = new Event(eventId, ownerId, "Rooftop", null, (short) 1, null, null, null, startsAt,
                startsAt.plusSeconds(3 * 3600),
                visibility, null, null, "EUR", status, NOW, NOW);
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
    }

    private void givenInviter(UUID userId, ParticipantRole role) {
        lenient().when(participantRepository.findByEventAndUser(eventId, userId))
                .thenReturn(Optional.of(
                        new EventParticipant(eventId, userId, role, ParticipantStatus.ACCEPTED, null, null, null, NOW,
                                NOW)));
    }

    private void givenActive(UUID userId) {
        when(userQuery.findActiveByIds(anyCollection())).thenReturn(List.of(user(userId)));
    }

    private PublicUser user(UUID id) {
        return new PublicUser(id, "u" + id.toString().substring(0, 6), "Name", null, null, null, false);
    }
}
