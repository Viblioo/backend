package com.revibe.backend.application.service.chat;

import com.revibe.backend.application.event.ChatMessageSentEvent;
import com.revibe.backend.application.ports.input.chat.SendChatMessageCommand;
import com.revibe.backend.application.ports.input.chat.SendChatMessageResult;
import com.revibe.backend.application.ports.input.chat.SendChatMessageUseCase;
import com.revibe.backend.application.ports.output.chat.ChatMessageIdGeneratorPort;
import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.domain.model.ChatMessage;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SendChatMessageService implements SendChatMessageUseCase {

    private final ChatAccessChecker accessChecker;
    private final ChatMessageRepositoryPort messageRepository;
    private final ChatMessageIdGeneratorPort idGenerator;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Override
    @Transactional
    public SendChatMessageResult send(SendChatMessageCommand command) {
        accessChecker.check(command.eventId(), command.senderId());

        ChatMessage message = ChatMessage.text(idGenerator.next(), command.eventId(), command.senderId(),
                command.body(), command.clientMessageId(), now());

        // Reintento del cliente (mismo clientMessageId): se devuelve el que ya estaba y no se vuelve a repartir
        if (!messageRepository.insertIfAbsent(message)) {
            ChatMessage existing = messageRepository
                    .findBySenderAndClientMessageId(command.senderId(), command.clientMessageId())
                    .orElseThrow(() -> new IllegalStateException("Conflicto en el insert pero el mensaje no existe"));
            log.debug("Mensaje repetido (mismo clientMessageId) de {} en el chat del evento {}", command.senderId(),
                    command.eventId());
            return new SendChatMessageResult(existing, false);
        }

        // Se reparte en tiempo real cuando haga commit (ver ChatMessageSentEvent)
        events.publishEvent(new ChatMessageSentEvent(message));
        // DEBUG: un chat activo generaría muchas líneas; el texto nunca se registra
        log.debug("Mensaje {} de {} en el chat del evento {}", message.getId(), command.senderId(), command.eventId());
        return new SendChatMessageResult(message, true);
    }

    /**
     * PostgreSQL guarda microsegundos: se trunca para que la respuesta del POST y lo que llega por WebSocket tengan el
     * mismo createdAt que devolverá luego el GET.
     */
    private Instant now() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
