package com.revibe.backend.infrastructure.config;

import com.revibe.backend.infrastructure.adapters.input.realtime.ChatRedisSubscriber;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Reparto de los mensajes del chat entre instancias del backend con Redis Pub/Sub. Cada mensaje nuevo se publica en el
 * canal chat:event:{eventId}; todas las instancias están suscritas a chat:event:* y lo reenvían a sus clientes STOMP.
 * Redis no guarda nada: quien no esté conectado lo recupera por REST con ?after=.
 */
@Configuration
public class RedisChatConfig {

    public static final String CHANNEL_PREFIX = "chat:event:";

    public static String channel(UUID eventId) {
        return CHANNEL_PREFIX + eventId;
    }

    @Bean
    public RedisMessageListenerContainer chatRedisListenerContainer(RedisConnectionFactory connectionFactory,
            ChatRedisSubscriber subscriber) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(subscriber, new PatternTopic(CHANNEL_PREFIX + "*"));
        return container;
    }
}
