package com.revibe.backend.infrastructure.adapters.input.notification;

import com.revibe.backend.application.event.ChatMessageSentEvent;
import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.notification.DeliverNotificationUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Entrega las notificaciones cuando la acción que las genera ha hecho commit, en otro hilo: ni la base de datos ni
 * Firebase retrasan la respuesta, y un fallo aquí solo deja una línea en el log.
 * <p>
 * fallbackExecution: si se publica sin transacción, sale igualmente.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final DeliverNotificationUseCase deliverNotification;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationRequested(NotificationRequest request) {
        try {
            deliverNotification.deliver(request);
        } catch (RuntimeException e) {
            log.error("No se pudo entregar la notificación {} a {}", request.type(), request.toUserId(), e);
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onChatMessage(ChatMessageSentEvent event) {
        try {
            deliverNotification.deliverChatMessage(event.message());
        } catch (RuntimeException e) {
            log.error("No se pudo mandar el push de {}", event, e);
        }
    }
}
