package com.revibe.backend.infrastructure.adapters.input.realtime;

import com.revibe.backend.infrastructure.config.RedisChatConfig;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;

/**
 * Recibe de Redis los mensajes del chat (de esta instancia o de otra) y los reenvía a los clientes STOMP suscritos a
 * /topic/events/{eventId}/messages.
 */
@Component
@RequiredArgsConstructor
public class ChatRedisSubscriber implements MessageListener {

    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String channel = new String(message.getChannel(), StandardCharsets.UTF_8);
        String eventId = channel.substring(RedisChatConfig.CHANNEL_PREFIX.length());

        // El cuerpo ya es JSON: se manda tal cual. Con send() no pasa por los converters, que lo volverían a
        // serializar como un string entre comillas.
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headers.setContentType(MimeTypeUtils.APPLICATION_JSON);
        headers.setLeaveMutable(true);
        messagingTemplate.send("/topic/events/" + eventId + "/messages",
                MessageBuilder.createMessage(message.getBody(), headers.getMessageHeaders()));
    }
}
