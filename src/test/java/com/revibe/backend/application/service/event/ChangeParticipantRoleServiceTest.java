package com.revibe.backend.application.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.ChangeParticipantRoleCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.domain.exception.EventAccessDeniedException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.exception.ParticipantNotFoundException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChangeParticipantRoleServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final UUID eventId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID targetId = UUID.randomUUID();

    private final EventRepositoryPort eventRepository = mock(EventRepositoryPort.class);
    private final EventParticipantRepositoryPort participantRepository = mock(EventParticipantRepositoryPort.class);
    private final ChangeParticipantRoleService service = new ChangeParticipantRoleService(eventRepository,
            participantRepository, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(mock(Event.class)));
    }

    @Test
    void savesTheNewAdmin() {
        givenRow(actorId, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var target = givenRow(targetId, ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        change(ParticipantRole.ADMIN);

        assertThat(target.getRole()).isEqualTo(ParticipantRole.ADMIN);
        verify(participantRepository).save(target);
    }

    @Test
    void doesNotSaveWhenNothingChanges() {
        givenRow(actorId, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        givenRow(targetId, ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);

        change(ParticipantRole.ADMIN);

        verify(participantRepository, never()).save(any());
    }

    @Test
    void anAdminWhoLeftIsDenied() {
        givenRow(actorId, ParticipantRole.ADMIN, ParticipantStatus.LEFT);
        givenRow(targetId, ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> change(ParticipantRole.ADMIN)).isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    void targetWithoutRowIsNotFound() {
        givenRow(actorId, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> change(ParticipantRole.ADMIN)).isInstanceOf(ParticipantNotFoundException.class);
    }

    @Test
    void unknownEventIsNotFound() {
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> change(ParticipantRole.ADMIN)).isInstanceOf(EventNotFoundException.class);
    }

    private void change(ParticipantRole role) {
        service.changeRole(new ChangeParticipantRoleCommand(eventId, actorId, targetId, role));
    }

    private EventParticipant givenRow(UUID userId, ParticipantRole role, ParticipantStatus status) {
        var row = new EventParticipant(eventId, userId, role, status, null, null, null, NOW, NOW);
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.of(row));
        return row;
    }
}
