package com.revibe.backend.infrastructure.adapters.output.realtime;

import com.revibe.backend.application.event.ChatMessageSentEvent;
import com.revibe.backend.infrastructure.adapters.input.rest.dto.ChatMessageResponse;
import com.revibe.backend.infrastructure.config.RedisChatConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publica en Redis cada mensaje nuevo del chat cuando se ha confirmado en la base de datos (si la transacción hace
 * rollback, no sale nada). Lo que se publica es el mismo JSON que devuelve el REST.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatMessageRedisPublisher {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final StringRedisTemplate redis;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageSent(ChatMessageSentEvent event) {
        try {
            String json = JSON.writeValueAsString(ChatMessageResponse.from(event.message()));
            redis.convertAndSend(RedisChatConfig.channel(event.message().getEventId()), json);
        } catch (RuntimeException e) {
            // El mensaje ya está guardado: el cliente lo recuperará al sincronizar con ?after=
            log.warn("No se pudo publicar en tiempo real {}", event, e);
        }
    }
}
