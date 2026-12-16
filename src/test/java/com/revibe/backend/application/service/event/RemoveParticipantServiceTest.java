package com.revibe.backend.application.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.RemoveParticipantCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphOutboxPort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.NotParticipantException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Clock;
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
class RemoveParticipantServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    private final UUID eventId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();
    private final UUID targetId = UUID.randomUUID();

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;
    @Mock
    private GraphOutboxPort outboxRepository;

    private RemoveParticipantService service;

    @BeforeEach
    void setUp() {
        service = new RemoveParticipantService(eventRepository, participantRepository, outboxRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
        Event event = new Event(eventId, ownerId, "Rooftop", null, (short) 1, null, null, null, NOW.plusSeconds(3600),
                NOW.plusSeconds(4 * 3600), EventVisibility.PUBLIC, null, null, "EUR", EventStatus.ACTIVE, NOW, NOW);
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
    }

    @Test
    void removingAnAcceptedParticipantSyncsTheGraph() {
        givenRow(ownerId, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var target = givenRow(targetId, ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);
        when(participantRepository.save(target)).thenReturn(target);

        service.remove(new RemoveParticipantCommand(eventId, ownerId, targetId));

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.REMOVED);
        var outbox = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outbox.capture());
        assertThat(outbox.getValue().getEventType()).isEqualTo(OutboxEventType.EVENT_LEFT);
    }

    @Test
    void cancellingAnInvitationDoesNotTouchTheGraph() {
        givenRow(ownerId, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var target = givenRow(targetId, ParticipantRole.MEMBER, ParticipantStatus.INVITED);
        when(participantRepository.save(target)).thenReturn(target);

        service.remove(new RemoveParticipantCommand(eventId, ownerId, targetId));

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.LEFT);
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void actorWithoutRowIsDenied() {
        when(participantRepository.findByEventAndUser(eventId, ownerId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(new RemoveParticipantCommand(eventId, ownerId, targetId)))
                .isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    void targetWithoutRowIsNotAParticipant() {
        givenRow(ownerId, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByEventAndUser(eventId, targetId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(new RemoveParticipantCommand(eventId, ownerId, targetId)))
                .isInstanceOf(NotParticipantException.class);
    }

    private EventParticipant givenRow(UUID userId, ParticipantRole role, ParticipantStatus status) {
        var row = new EventParticipant(eventId, userId, role, status, null, null, null, NOW, NOW);
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.of(row));
        return row;
    }
}
