package com.revibe.backend.application.ports.input.notification;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.domain.model.ChatMessage;

/** Entrega de notificaciones. Lo llama el listener cuando la acción ya se ha confirmado, no los controllers. */
public interface DeliverNotificationUseCase {

    /**
     * La guarda en la actividad y manda el push. No hace nada si es a uno mismo, si hay bloqueo entre los dos o si
     * alguno no está activo. Con el tipo desactivado en las preferencias, se guarda pero no hay push.
     */
    void deliver(NotificationRequest request);

    /**
     * Push de un mensaje del chat del plan a los demás participantes. No va a la actividad. Respeta el silenciado del
     * chat y la preferencia "chat".
     */
    void deliverChatMessage(ChatMessage message);
}
