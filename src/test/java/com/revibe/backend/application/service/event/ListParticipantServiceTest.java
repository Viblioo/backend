package com.revibe.backend.application.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.GetEventQuery;
import com.revibe.backend.application.ports.input.event.GetEventResult;
import com.revibe.backend.application.ports.input.event.GetEventUseCase;
import com.revibe.backend.application.ports.input.event.ListParticipantQuery;
import com.revibe.backend.application.ports.output.event.ParticipantQueryPort;
import com.revibe.backend.application.ports.output.event.ParticipantSummary;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ListParticipantServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    private final UUID eventId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();
    private final UUID viewerId = UUID.randomUUID();
    private final UUID lastRead = UUID.randomUUID();

    @Mock
    private GetEventUseCase getEventUseCase;
    @Mock
    private EventMemberAccess memberAccess;
    @Mock
    private ParticipantQueryPort participantQuery;
    @Mock
    private FileStoragePort fileStorage;

    private ListParticipantService service;

    @BeforeEach
    void setUp() {
        service = new ListParticipantService(getEventUseCase, memberAccess, participantQuery, fileStorage);
    }

    @Test
    void acceptedAreVisibleToAnOutsiderWhoCanSeeTheEventButWithoutTheReadMarker() {
        givenViewerSeesEventWithStatus(null);
        givenOneAccepted();

        var views = service.list(new ListParticipantQuery(eventId, viewerId, ParticipantStatus.ACCEPTED));

        assertThat(views).singleElement().satisfies(view -> {
            assertThat(view.userId()).isEqualTo(ownerId);
            assertThat(view.avatarUrl()).isEqualTo("https://cdn.revibe.test/avatars/o.jpg");
            assertThat(view.joinedAt()).isEqualTo(NOW);
            assertThat(view.lastReadMessageId()).isNull();
        });
    }

    @Test
    void acceptedParticipantsAlsoSeeTheReadMarker() {
        givenViewerSeesEventWithStatus(ParticipantStatus.ACCEPTED);
        givenOneAccepted();

        var views = service.list(new ListParticipantQuery(eventId, viewerId, ParticipantStatus.ACCEPTED));

        assertThat(views).singleElement().satisfies(view -> assertThat(view.lastReadMessageId()).isEqualTo(lastRead));
    }

    @Test
    void acceptedGivesNotFoundWhenTheViewerCannotSeeTheEvent() {
        when(getEventUseCase.get(new GetEventQuery(eventId, viewerId))).thenThrow(new EventNotFoundException());

        assertThatThrownBy(() -> service.list(new ListParticipantQuery(eventId, viewerId, ParticipantStatus.ACCEPTED)))
                .isInstanceOf(EventNotFoundException.class);
        verifyNoInteractions(participantQuery);
    }

    @Test
    void invitedRequireBeingAnAcceptedParticipant() {
        when(memberAccess.requireAccepted(eventId, viewerId)).thenThrow(new EventAccessDeniedException());

        assertThatThrownBy(() -> service.list(new ListParticipantQuery(eventId, viewerId, ParticipantStatus.INVITED)))
                .isInstanceOf(EventAccessDeniedException.class);
        verifyNoInteractions(participantQuery);
    }

    @Test
    void requestedAreOnlyForOrganizers() {
        when(memberAccess.requireAccepted(eventId, viewerId)).thenReturn(participant(ParticipantRole.MEMBER));

        assertThatThrownBy(
                () -> service.list(new ListParticipantQuery(eventId, viewerId, ParticipantStatus.REQUESTED)))
                .isInstanceOf(EventAccessDeniedException.class);
        verifyNoInteractions(participantQuery);
    }

    @Test
    void organizersSeeRequests() {
        when(memberAccess.requireAccepted(eventId, viewerId)).thenReturn(participant(ParticipantRole.ADMIN));
        when(participantQuery.findByEvent(eventId, ParticipantStatus.REQUESTED, viewerId)).thenReturn(List.of());

        assertThat(service.list(new ListParticipantQuery(eventId, viewerId, ParticipantStatus.REQUESTED))).isEmpty();
    }

    @Test
    void leftCannotBeListed() {
        assertThatThrownBy(() -> service.list(new ListParticipantQuery(eventId, viewerId, ParticipantStatus.LEFT)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(participantQuery, getEventUseCase, memberAccess);
    }

    private void givenViewerSeesEventWithStatus(ParticipantStatus status) {
        Event event = new Event(eventId, ownerId, "Rooftop", null, (short) 1, null, null, null, NOW.plusSeconds(3600),
                NOW.plusSeconds(4 * 3600), EventVisibility.PUBLIC, null, null, "EUR", EventStatus.ACTIVE, NOW, NOW);
        when(getEventUseCase.get(any())).thenReturn(new GetEventResult(event, null, 1, 0,
                status != null ? ParticipantRole.MEMBER : null, status));
    }

    private void givenOneAccepted() {
        when(participantQuery.findByEvent(eventId, ParticipantStatus.ACCEPTED, viewerId))
                .thenReturn(List.of(new ParticipantSummary(ownerId, "lucia", "Lucía", null, "avatars/o.jpg",
                        ParticipantRole.OWNER, ParticipantStatus.ACCEPTED, null, NOW, lastRead)));
        when(fileStorage.getUrl("avatars/o.jpg")).thenReturn("https://cdn.revibe.test/avatars/o.jpg");
    }

    private EventParticipant participant(ParticipantRole role) {
        return new EventParticipant(eventId, viewerId, role, ParticipantStatus.ACCEPTED, null, null, null, NOW, NOW);
    }
}
