package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.InvalidChatMessageException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ChatMessageTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    private final UUID id = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final UUID senderId = UUID.randomUUID();
    private final UUID clientMessageId = UUID.randomUUID();

    @Test
    void textMessageIsStrippedAndHasNoPayload() {
        var message = ChatMessage.text(id, eventId, senderId, "  hola  ", clientMessageId, NOW);

        assertThat(message.getId()).isEqualTo(id);
        assertThat(message.getEventId()).isEqualTo(eventId);
        assertThat(message.getSenderId()).isEqualTo(senderId);
        assertThat(message.getMessageType()).isEqualTo(ChatMessageType.TEXT);
        assertThat(message.getBody()).isEqualTo("hola");
        assertThat(message.getPayload()).isNull();
        assertThat(message.getClientMessageId()).isEqualTo(clientMessageId);
        assertThat(message.getCreatedAt()).isEqualTo(NOW);
        assertThat(message.isDeleted()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\n\t"})
    void emptyBodyIsRejected(String body) {
        assertThatThrownBy(() -> ChatMessage.text(id, eventId, senderId, body, clientMessageId, NOW))
                .isInstanceOfSatisfying(InvalidChatMessageException.class,
                        e -> assertThat(e.getField()).isEqualTo("body"));
    }

    @Test
    void bodyAtTheLimitIsAccepted() {
        String body = "a".repeat(ChatMessage.MAX_BODY_LENGTH);

        assertThat(ChatMessage.text(id, eventId, senderId, body, clientMessageId, NOW).getBody()).hasSize(
                ChatMessage.MAX_BODY_LENGTH);
    }

    @Test
    void bodyOverTheLimitIsRejected() {
        String body = "a".repeat(ChatMessage.MAX_BODY_LENGTH + 1);

        assertThatThrownBy(() -> ChatMessage.text(id, eventId, senderId, body, clientMessageId, NOW))
                .isInstanceOfSatisfying(InvalidChatMessageException.class,
                        e -> assertThat(e.getField()).isEqualTo("body"));
    }

    @Test
    void systemMessageHasNoSenderAndCarriesThePayload() {
        var message = ChatMessage.system(id, eventId, "{\"kind\":\"joined\"}", NOW);

        assertThat(message.getSenderId()).isNull();
        assertThat(message.getMessageType()).isEqualTo(ChatMessageType.SYSTEM);
        assertThat(message.getBody()).isNull();
        assertThat(message.getPayload()).isEqualTo("{\"kind\":\"joined\"}");
    }
}
