package com.revibe.backend.application.service.notification;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.input.notification.DeliverNotificationUseCase;
import com.revibe.backend.application.ports.output.event.EventRepositoryPort;
import com.revibe.backend.application.ports.output.notification.ChatRecipientsPort;
import com.revibe.backend.application.ports.output.notification.NotificationRepositoryPort;
import com.revibe.backend.application.ports.output.notification.StoredNotification;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.domain.model.ChatMessageType;
import com.revibe.backend.domain.model.Event;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Sin @Transactional a propósito: la notificación se guarda en una sola sentencia y después se llama a Firebase. Con
 * una transacción abierta, una conexión de la base de datos se quedaría ocupada lo que tarde Firebase.
 */
@Service
@RequiredArgsConstructor
public class DeliverNotificationService implements DeliverNotificationUseCase {

    /** Clave de user_settings.notif_prefs para los mensajes del chat, que no son un NotificationType. */
    static final String CHAT_PREF = "chat";

    private final NotificationRepositoryPort notifications;
    private final ChatRecipientsPort chatRecipients;
    private final EventRepositoryPort eventRepository;
    private final UserQueryPort userQuery;
    private final SocialGraphPort socialGraph;
    private final PushDispatcher push;
    private final Clock clock;

    @Override
    public void deliver(NotificationRequest request) {
        UUID toUserId = request.toUserId();
        UUID fromUserId = request.fromUserId();
        if (toUserId.equals(fromUserId) || userQuery.findActive(toUserId).isEmpty()) {
            return;
        }
        PublicUser actor = null;
        if (fromUserId != null) {
            actor = userQuery.findActive(fromUserId).orElse(null);
            if (actor == null || socialGraph.isBlockedEitherWay(toUserId, fromUserId)) {
                return;
            }
        }

        StoredNotification stored = notifications.saveOrGroup(request, now());
        if (!stored.repeated() || request.type().pushOnRepeat()) {
            push.send(List.of(toUserId), request.type().key(), PushTexts.of(request, actor, stored));
        }
    }

    @Override
    public void deliverChatMessage(ChatMessage message) {
        // Los avisos del sistema (gasto borrado, pago confirmado) se ven en el chat, pero no merecen un push
        if (message.getSenderId() == null || message.getMessageType() == ChatMessageType.SYSTEM) {
            return;
        }
        List<UUID> recipients = chatRecipients.findChatRecipients(message.getEventId(), message.getSenderId(), now());
        if (recipients.isEmpty()) {
            return;
        }
        Optional<Event> event = eventRepository.findById(message.getEventId());
        Optional<PublicUser> sender = userQuery.findActive(message.getSenderId());
        if (event.isPresent() && sender.isPresent()) {
            push.send(recipients, CHAT_PREF, PushTexts.ofChat(message, sender.get(), event.get()));
        }
    }

    /** PostgreSQL guarda microsegundos. */
    private Instant now() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
