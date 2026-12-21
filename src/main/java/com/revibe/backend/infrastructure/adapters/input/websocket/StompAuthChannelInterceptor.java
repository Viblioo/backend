package com.revibe.backend.infrastructure.adapters.input.websocket;

import com.revibe.backend.application.ports.input.chat.CheckChatAccessUseCase;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.domain.exception.ChatNotAvailableException;
import com.revibe.backend.domain.exception.EventNotFoundException;
import com.revibe.backend.infrastructure.adapters.input.rest.security.BearerToken;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Seguridad del WebSocket. El handshake HTTP de /ws es público: la autenticación va en el frame CONNECT.
 * <ul>
 * <li>CONNECT: cabecera nativa "Authorization: Bearer &lt;token&gt;", resuelta igual que OpaqueTokenAuthFilter. El
 * usuario queda asociado a la sesión STOMP.</li>
 * <li>SUBSCRIBE: solo a /topic/events/{eventId}/messages y solo si es participante aceptado del evento.</li>
 * <li>SEND: no se permite, se envía por REST.</li>
 * </ul>
 * Si algo falla se lanza MessageDeliveryException y el cliente recibe un frame ERROR.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern CHAT_TOPIC = Pattern
            .compile("^/topic/events/([0-9a-fA-F-]{36})/messages$");

    private final SessionPort sessions;
    private final CheckChatAccessUseCase checkChatAccessUseCase;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message; // heartbeats
        }

        switch (accessor.getCommand()) {
            case CONNECT -> authenticate(accessor);
            case SUBSCRIBE -> authorizeSubscription(accessor);
            case SEND -> throw new MessageDeliveryException("Los mensajes se envían por REST");
            default -> {
                // DISCONNECT, UNSUBSCRIBE...: nada que comprobar
            }
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        UUID userId = BearerToken.from(accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION))
                .flatMap(sessions::resolve)
                .orElseThrow(() -> {
                    log.debug("CONNECT de WebSocket rechazado: sin token o token no válido");
                    return new MessageDeliveryException("Sin token o token no válido");
                });

        accessor.setUser(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
        log.debug("WebSocket conectado: {} (sesión STOMP {})", userId, accessor.getSessionId());
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        UUID userId = userId(accessor.getUser());

        String destination = accessor.getDestination();
        Matcher matcher = destination == null ? null : CHAT_TOPIC.matcher(destination);
        if (matcher == null || !matcher.matches()) {
            throw new MessageDeliveryException("Destino no permitido");
        }

        UUID eventId;
        try {
            eventId = UUID.fromString(matcher.group(1));
        } catch (IllegalArgumentException e) {
            throw new MessageDeliveryException("Destino no permitido");
        }

        try {
            checkChatAccessUseCase.checkAccess(eventId, userId);
        } catch (EventNotFoundException | ChatNotAvailableException e) {
            log.debug("Suscripción de {} al chat del evento {} rechazada: {}", userId, eventId, e.getMessage());
            throw new MessageDeliveryException(e.getMessage());
        }
        log.debug("{} se suscribe al chat del evento {}", userId, eventId);
    }

    /** El usuario que dejó el CONNECT. Sin él (no debería pasar), no autenticado. */
    private static UUID userId(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth && auth.getPrincipal() instanceof UUID id) {
            return id;
        }
        throw new MessageDeliveryException("Sin token o token no válido");
    }
}
