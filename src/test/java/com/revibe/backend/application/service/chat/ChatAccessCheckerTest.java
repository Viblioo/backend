package com.revibe.backend.application.service.chat;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ChatAccessCheckerTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;

    private ChatAccessChecker checker;

    @BeforeEach
    void setUp() {
        checker = new ChatAccessChecker(eventRepository, participantRepository);
    }

    @Test
    void acceptedParticipantHasAccess() {
        givenEvent();
        when(participantRepository.findStatus(eventId, userId)).thenReturn(Optional.of(ParticipantStatus.ACCEPTED));

        assertThatCode(() -> checker.check(eventId, userId)).doesNotThrowAnyException();
    }

    @Test
    void missingEventIsNotFound() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checker.check(eventId, userId)).isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void userWithoutRowHasNoAccess() {
        givenEvent();
        when(participantRepository.findStatus(eventId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checker.check(eventId, userId)).isInstanceOf(ChatNotAvailableException.class);
    }

    @ParameterizedTest
    @EnumSource(value = ParticipantStatus.class, names = "ACCEPTED", mode = EnumSource.Mode.EXCLUDE)
    void onlyAcceptedParticipantsHaveAccess(ParticipantStatus status) {
        givenEvent();
        when(participantRepository.findStatus(eventId, userId)).thenReturn(Optional.of(status));

        assertThatThrownBy(() -> checker.check(eventId, userId)).isInstanceOf(ChatNotAvailableException.class);
    }

    private void givenEvent() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(mock(Event.class)));
    }
}
