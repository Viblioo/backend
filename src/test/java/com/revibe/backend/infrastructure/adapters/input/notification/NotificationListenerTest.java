package com.revibe.backend.infrastructure.adapters.input.notification;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import com.revibe.backend.application.event.ChatMessageSentEvent;
import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.notification.DeliverNotificationUseCase;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.domain.model.NotificationType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationListenerTest {

    private final DeliverNotificationUseCase deliver = mock(DeliverNotificationUseCase.class);
    private final NotificationListener listener = new NotificationListener(deliver);

    @Test
    void aFailureDoesNotLeaveTheListener() {
        doThrow(new IllegalStateException("BD caída")).when(deliver).deliver(any());
        doThrow(new IllegalStateException("Firebase caído")).when(deliver).deliverChatMessage(any());

        assertThatCode(() -> {
            listener.onNotificationRequested(NotificationRequest.fromUser(NotificationType.FOLLOW, UUID.randomUUID(),
                    UUID.randomUUID()));
            listener.onChatMessage(new ChatMessageSentEvent(ChatMessage.text(UUID.randomUUID(), UUID.randomUUID(),
                    UUID.randomUUID(), "hola", UUID.randomUUID(), Instant.now())));
        }).doesNotThrowAnyException();
    }
}
