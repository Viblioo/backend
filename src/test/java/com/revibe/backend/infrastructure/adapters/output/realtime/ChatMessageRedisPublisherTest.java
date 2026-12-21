package com.revibe.backend.infrastructure.adapters.output.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.event.ChatMessageSentEvent;
import com.revibe.backend.domain.model.ChatMessage;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

@ExtendWith(MockitoExtension.class)
class ChatMessageRedisPublisherTest {

    private final UUID eventId = UUID.randomUUID();
    private final ChatMessage message = ChatMessage.text(UUID.randomUUID(), eventId, UUID.randomUUID(), "hola",
            UUID.randomUUID(), Instant.parse("2026-12-02T10:00:00Z"));

    @Mock
    private StringRedisTemplate redis;

    private ChatMessageRedisPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new ChatMessageRedisPublisher(redis);
    }

    @Test
    void publishesTheRestJsonOnTheEventChannel() {
        publisher.onMessageSent(new ChatMessageSentEvent(message));

        var json = ArgumentCaptor.forClass(String.class);
        verify(redis).convertAndSend(eq("chat:event:" + eventId), json.capture());
        assertThat(json.getValue())
                .contains("\"id\":\"" + message.getId() + "\"")
                .contains("\"type\":\"text\"")
                .contains("\"body\":\"hola\"")
                .contains("\"createdAt\":\"2026-12-02T10:00:00Z\"");
    }

    @Test
    void redisFailureDoesNotPropagate() {
        when(redis.convertAndSend(anyString(), anyString())).thenThrow(new RedisConnectionFailureException("caído"));

        assertThatCode(() -> publisher.onMessageSent(new ChatMessageSentEvent(message))).doesNotThrowAnyException();
    }
}
