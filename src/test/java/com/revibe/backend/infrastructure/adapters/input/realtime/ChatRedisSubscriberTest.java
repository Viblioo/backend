package com.revibe.backend.infrastructure.adapters.input.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.DefaultMessage;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.util.MimeTypeUtils;

@ExtendWith(MockitoExtension.class)
class ChatRedisSubscriberTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private ChatRedisSubscriber subscriber;

    @Test
    @SuppressWarnings("unchecked")
    void forwardsTheJsonAsIsToTheEventTopic() {
        UUID eventId = UUID.randomUUID();
        String json = "{\"id\":\"x\",\"body\":\"hola\"}";

        subscriber.onMessage(new DefaultMessage(("chat:event:" + eventId).getBytes(StandardCharsets.UTF_8),
                json.getBytes(StandardCharsets.UTF_8)), "chat:event:*".getBytes(StandardCharsets.UTF_8));

        var sent = ArgumentCaptor.forClass(Message.class);
        verify(messagingTemplate).send(eq("/topic/events/" + eventId + "/messages"), sent.capture());
        assertThat(new String((byte[]) sent.getValue().getPayload(), StandardCharsets.UTF_8)).isEqualTo(json);
        assertThat(SimpMessageHeaderAccessor.wrap(sent.getValue()).getContentType())
                .isEqualTo(MimeTypeUtils.APPLICATION_JSON);
    }
}
