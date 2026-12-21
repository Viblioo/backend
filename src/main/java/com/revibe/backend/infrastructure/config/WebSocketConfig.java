package com.revibe.backend.infrastructure.config;

import com.revibe.backend.infrastructure.adapters.input.websocket.StompAuthChannelInterceptor;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP sobre WebSocket en /ws (sin SockJS: los clientes son la app móvil). Broker simple en memoria por instancia en
 * /topic; entre instancias los mensajes se reparten por Redis (ver RedisChatConfig).
 * <p>
 * El cliente se suscribe a /topic/events/{eventId}/messages. No envía por STOMP: envía por REST.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /** Heartbeat en los dos sentidos: detecta conexiones muertas (el móvil pierde cobertura...). */
    private static final long HEARTBEAT_MS = 10_000;

    private final StompAuthChannelInterceptor authInterceptor;
    private final String[] allowedOrigins;
    private final ThreadPoolTaskScheduler heartbeatScheduler;

    public WebSocketConfig(StompAuthChannelInterceptor authInterceptor,
            @Value("${revibe.security.allowed-origins:}")
            String allowedOrigins) {
        this.authInterceptor = authInterceptor;
        this.allowedOrigins = Stream.of(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toArray(String[]::new);

        // Solo para los heartbeats. No es un bean para no interferir con el scheduler de los @Scheduled.
        this.heartbeatScheduler = new ThreadPoolTaskScheduler();
        this.heartbeatScheduler.setPoolSize(1);
        this.heartbeatScheduler.setThreadNamePrefix("stomp-heartbeat-");
        this.heartbeatScheduler.initialize();
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Las apps nativas no mandan Origin; esto solo afecta a clientes web
        registry.addEndpoint("/ws").setAllowedOrigins(allowedOrigins);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic")
                .setHeartbeatValue(new long[]{HEARTBEAT_MS, HEARTBEAT_MS})
                .setTaskScheduler(heartbeatScheduler);
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
