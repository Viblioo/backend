package com.revibe.backend.application.service.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.chat.MarkChatReadCommand;
import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.domain.exception.ChatMessageNotFoundException;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MarkChatReadServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    private final UUID eventId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID messageId = UUID.randomUUID();

    @Mock
    private ChatAccessChecker accessChecker;
    @Mock
    private ChatMessageRepositoryPort messageRepository;
    @Mock
    private EventParticipantRepositoryPort participantRepository;

    private MarkChatReadService service;

    @BeforeEach
    void setUp() {
        service = new MarkChatReadService(accessChecker, messageRepository, participantRepository);
    }

    @Test
    void advancesAndReturnsTheStoredPointer() {
        givenMessageInEvent();
        givenRowWithLastRead(messageId);

        var result = service.markRead(command());

        verify(participantRepository).advanceLastRead(eventId, userId, messageId);
        assertThat(result.eventId()).isEqualTo(eventId);
        assertThat(result.lastReadMessageId()).isEqualTo(messageId);
    }

    @Test
    void returnsTheNewerPointerWhenAnotherDeviceReadFurther() {
        UUID newer = UUID.randomUUID();
        givenMessageInEvent();
        when(participantRepository.advanceLastRead(eventId, userId, messageId)).thenReturn(false);
        givenRowWithLastRead(newer);

        var result = service.markRead(command());

        assertThat(result.lastReadMessageId()).isEqualTo(newer);
    }

    @Test
    void messageFromAnotherEventIsNotFound() {
        when(messageRepository.findByIdAndEvent(messageId, eventId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(command())).isInstanceOf(ChatMessageNotFoundException.class);
        verify(participantRepository, never()).advanceLastRead(any(), any(), any());
    }

    @Test
    void userWithoutAccessCannotMarkRead() {
        doThrow(new ChatNotAvailableException()).when(accessChecker).check(eventId, userId);

        assertThatThrownBy(() -> service.markRead(command())).isInstanceOf(ChatNotAvailableException.class);
        verify(participantRepository, never()).advanceLastRead(any(), any(), any());
    }

    private MarkChatReadCommand command() {
        return new MarkChatReadCommand(eventId, userId, messageId);
    }

    private void givenMessageInEvent() {
        when(messageRepository.findByIdAndEvent(messageId, eventId)).thenReturn(Optional.of(
                ChatMessage.text(messageId, eventId, UUID.randomUUID(), "hola", UUID.randomUUID(), NOW)));
    }

    private void givenRowWithLastRead(UUID lastRead) {
        when(participantRepository.findByEventAndUser(eventId, userId)).thenReturn(Optional.of(new EventParticipant(
                eventId, userId, ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED, null, lastRead, null, NOW, NOW)));
    }
}
