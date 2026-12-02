package com.revibe.backend.infrastructure.adapters.input.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.chat.CheckChatAccessUseCase;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import java.security.Principal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class StompAuthChannelInterceptorTest {

    private static final String TOKEN = "token-valido";

    private final UUID userId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final MessageChannel channel = mock(MessageChannel.class);

    @Mock
    private SessionPort sessions;
    @Mock
    private CheckChatAccessUseCase checkChatAccessUseCase;

    private StompAuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new StompAuthChannelInterceptor(sessions, checkChatAccessUseCase);
    }

    @Test
    void connectWithValidTokenSetsTheUser() {
        when(sessions.resolve(TOKEN)).thenReturn(Optional.of(userId));
        StompHeaderAccessor accessor = accessor(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer " + TOKEN);

        Message<?> result = interceptor.preSend(message(accessor), channel);

        Principal user = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class).getUser();
        assertThat(user).isInstanceOfSatisfying(UsernamePasswordAuthenticationToken.class,
                auth -> assertThat(auth.getPrincipal()).isEqualTo(userId));
    }

    @Test
    void connectWithoutTokenIsRejected() {
        assertThatThrownBy(() -> interceptor.preSend(message(accessor(StompCommand.CONNECT)), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void connectWithUnknownTokenIsRejected() {
        when(sessions.resolve("caducado")).thenReturn(Optional.empty());
        StompHeaderAccessor accessor = accessor(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer caducado");

        assertThatThrownBy(() -> interceptor.preSend(message(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void participantCanSubscribeToTheEventChat() {
        StompHeaderAccessor accessor = subscribe("/topic/events/" + eventId + "/messages");

        assertThatCode(() -> interceptor.preSend(message(accessor), channel)).doesNotThrowAnyException();
        verify(checkChatAccessUseCase).checkAccess(eventId, userId);
    }

    @Test
    void subscriptionWithoutAccessIsRejected() {
        doThrow(new ChatNotAvailableException()).when(checkChatAccessUseCase).checkAccess(eventId, userId);

        assertThatThrownBy(
                () -> interceptor.preSend(message(subscribe("/topic/events/" + eventId + "/messages")), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void subscriptionToAMissingEventIsRejected() {
        doThrow(new EventNotFoundException()).when(checkChatAccessUseCase).checkAccess(eventId, userId);

        assertThatThrownBy(
                () -> interceptor.preSend(message(subscribe("/topic/events/" + eventId + "/messages")), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void subscriptionToAnotherDestinationIsRejected() {
        for (String destination : List.of("/topic/otra-cosa", "/topic/events/no-es-un-uuid/messages",
                "/topic/events/" + eventId + "/messages/extra", "/user/queue/x")) {
            assertThatThrownBy(() -> interceptor.preSend(message(subscribe(destination)), channel))
                    .as(destination)
                    .isInstanceOf(MessageDeliveryException.class);
        }
        verify(checkChatAccessUseCase, never()).checkAccess(any(), any());
    }

    @Test
    void subscriptionWithoutConnectedUserIsRejected() {
        StompHeaderAccessor accessor = accessor(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/events/" + eventId + "/messages");

        assertThatThrownBy(() -> interceptor.preSend(message(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void sendIsRejected() {
        StompHeaderAccessor accessor = accessor(StompCommand.SEND);
        accessor.setDestination("/app/chat");

        assertThatThrownBy(() -> interceptor.preSend(message(accessor), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void disconnectPasses() {
        assertThatCode(() -> interceptor.preSend(message(accessor(StompCommand.DISCONNECT)), channel))
                .doesNotThrowAnyException();
    }

    private StompHeaderAccessor subscribe(String destination) {
        StompHeaderAccessor accessor = accessor(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setUser(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
        return accessor;
    }

    private static StompHeaderAccessor accessor(StompCommand command) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setLeaveMutable(true);
        return accessor;
    }

    private static Message<byte[]> message(StompHeaderAccessor accessor) {
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
