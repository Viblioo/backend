package com.revibe.backend.application.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.event.DeclineInvitationCommand;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.domain.exception.NoPendingInvitationException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeclineInvitationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    private final UUID eventId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;

    private DeclineInvitationService service;

    @BeforeEach
    void setUp() {
        service = new DeclineInvitationService(eventRepository, participantRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
        Event event = new Event(eventId, UUID.randomUUID(), "Rooftop", null, (short) 1, null, null, null,
                NOW.plusSeconds(3600), NOW.plusSeconds(4 * 3600), EventVisibility.PRIVATE, null, null, "EUR",
                EventStatus.ACTIVE, NOW, NOW);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
    }

    @Test
    void anInvitedUserDeclines() {
        var row = new EventParticipant(eventId, userId, ParticipantRole.MEMBER, ParticipantStatus.INVITED, null, null,
                null, NOW, NOW);
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.of(row));
        when(participantRepository.save(row)).thenReturn(row);

        var result = service.decline(new DeclineInvitationCommand(eventId, userId));

        assertThat(result.status()).isEqualTo(ParticipantStatus.DECLINED);
    }

    @Test
    void withoutRowThereIsNoInvitation() {
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.decline(new DeclineInvitationCommand(eventId, userId)))
                .isInstanceOf(NoPendingInvitationException.class);
    }
}
