package com.revibe.backend.application.service.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.ChatMessageSentEvent;
import com.revibe.backend.application.ports.input.chat.SendChatMessageCommand;
import com.revibe.backend.application.ports.output.chat.ChatMessageIdGeneratorPort;
import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.exception.InvalidChatMessageException;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.domain.model.ChatMessageType;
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
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class SendChatMessageServiceTest {

    /** Con nanosegundos: el servicio tiene que truncarlos a microsegundos, como PostgreSQL. */
    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00.123456789Z");
    private static final Instant NOW_MICROS = Instant.parse("2026-12-02T10:00:00.123456Z");

    private final UUID eventId = UUID.randomUUID();
    private final UUID senderId = UUID.randomUUID();
    private final UUID clientMessageId = UUID.randomUUID();
    private final UUID messageId = UUID.randomUUID();

    @Mock
    private ChatAccessChecker accessChecker;
    @Mock
    private ChatMessageRepositoryPort messageRepository;
    @Mock
    private ChatMessageIdGeneratorPort idGenerator;
    @Mock
    private ApplicationEventPublisher events;

    private SendChatMessageService service;

    @BeforeEach
    void setUp() {
        service = new SendChatMessageService(accessChecker, messageRepository, idGenerator, events,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void newMessageIsSavedAndPublished() {
        when(idGenerator.next()).thenReturn(messageId);
        when(messageRepository.insertIfAbsent(any())).thenReturn(true);

        var result = service.send(command(" hola "));

        assertThat(result.created()).isTrue();
        var message = result.message();
        assertThat(message.getId()).isEqualTo(messageId);
        assertThat(message.getEventId()).isEqualTo(eventId);
        assertThat(message.getSenderId()).isEqualTo(senderId);
        assertThat(message.getMessageType()).isEqualTo(ChatMessageType.TEXT);
        assertThat(message.getBody()).isEqualTo("hola");
        assertThat(message.getClientMessageId()).isEqualTo(clientMessageId);
        assertThat(message.getCreatedAt()).isEqualTo(NOW_MICROS);

        var published = ArgumentCaptor.forClass(ChatMessageSentEvent.class);
        verify(events).publishEvent(published.capture());
        assertThat(published.getValue().message()).isSameAs(message);
    }

    @Test
    void retryReturnsTheStoredMessageWithoutPublishing() {
        var stored = ChatMessage.text(UUID.randomUUID(), eventId, senderId, "hola", clientMessageId,
                NOW_MICROS.minusSeconds(5));
        when(idGenerator.next()).thenReturn(messageId);
        when(messageRepository.insertIfAbsent(any())).thenReturn(false);
        when(messageRepository.findBySenderAndClientMessageId(senderId, clientMessageId))
                .thenReturn(Optional.of(stored));

        var result = service.send(command("hola"));

        assertThat(result.created()).isFalse();
        assertThat(result.message()).isSameAs(stored);
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void userWithoutAccessCannotSend() {
        doThrow(new ChatNotAvailableException()).when(accessChecker).check(eventId, senderId);

        assertThatThrownBy(() -> service.send(command("hola"))).isInstanceOf(ChatNotAvailableException.class);
        verify(messageRepository, never()).insertIfAbsent(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void emptyBodyIsRejectedAndNothingIsSaved() {
        when(idGenerator.next()).thenReturn(messageId);

        assertThatThrownBy(() -> service.send(command("   "))).isInstanceOf(InvalidChatMessageException.class);
        verify(messageRepository, never()).insertIfAbsent(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    private SendChatMessageCommand command(String body) {
        return new SendChatMessageCommand(eventId, senderId, body, clientMessageId);
    }
}
