package com.revibe.backend.application.service.chat;

import com.revibe.backend.application.event.ChatMessageSentEvent;
import com.revibe.backend.application.ports.output.chat.ChatMessageIdGeneratorPort;
import com.revibe.backend.application.ports.output.chat.ChatMessageRepositoryPort;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.domain.model.Expense;
import com.revibe.backend.domain.model.Settlement;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publica en el chat del evento lo que pasa en el Tricount. Va dentro de la transacción del caso de uso: si algo falla,
 * no queda ni el gasto ni el mensaje, y el reparto en tiempo real sale al hacer commit (ChatMessageSentEvent). El texto
 * del usuario (el concepto) va siempre en body; el payload se monta a mano y solo lleva ids y números.
 */
@Component
@RequiredArgsConstructor
public class ExpenseChatNotifier {

    private final ChatMessageRepositoryPort messageRepository;
    private final ChatMessageIdGeneratorPort idGenerator;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public void expenseAdded(Expense expense, String currency) {
        String payload = "{\"expenseId\":\"%s\",\"amountCents\":%d,\"currency\":\"%s\",\"payerId\":\"%s\"}"
                .formatted(expense.getId(), expense.getAmountCents(), currency, expense.getPayerId());
        publish(ChatMessage.expense(idGenerator.next(), expense.getEventId(), expense.getCreatedBy(),
                expense.getDescription(), payload, expense.getClientRequestId(), now()));
    }

    public void expenseDeleted(Expense expense, UUID actorId) {
        String payload = "{\"type\":\"EXPENSE_DELETED\",\"expenseId\":\"%s\",\"actorId\":\"%s\"}"
                .formatted(expense.getId(), actorId);
        publish(ChatMessage.system(idGenerator.next(), expense.getEventId(), expense.getDescription(), payload,
                now()));
    }

    public void settlementConfirmed(Settlement settlement, String currency) {
        String payload = ("{\"type\":\"SETTLEMENT_CONFIRMED\",\"settlementId\":\"%s\",\"fromUserId\":\"%s\","
                + "\"toUserId\":\"%s\",\"amountCents\":%d,\"currency\":\"%s\"}")
                .formatted(settlement.getId(), settlement.getFromUserId(), settlement.getToUserId(),
                        settlement.getAmountCents(), currency);
        publish(ChatMessage.system(idGenerator.next(), settlement.getEventId(), null, payload, now()));
    }

    /** Si ya existía (reintento con el mismo clientMessageId) no se vuelve a repartir. */
    private void publish(ChatMessage message) {
        if (messageRepository.insertIfAbsent(message)) {
            events.publishEvent(new ChatMessageSentEvent(message));
        }
    }

    /** Mismo truncado que SendChatMessageService: PostgreSQL guarda microsegundos. */
    private Instant now() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
