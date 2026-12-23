package com.revibe.backend.application.service.notification;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.output.notification.PushMessage;
import com.revibe.backend.application.ports.output.notification.StoredNotification;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.domain.model.ChatMessage;
import com.revibe.backend.domain.model.ChatMessageType;
import com.revibe.backend.domain.model.Event;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Textos de los push (en español, como los emails). Los de la actividad los pinta la app con el tipo y los datos. */
final class PushTexts {

    /** Un push admite 4 KB en total: los mensajes largos se cortan. */
    static final int MAX_CHAT_PREVIEW = 200;

    private PushTexts() {
    }

    static PushMessage of(NotificationRequest request, @Nullable
    PublicUser actor, StoredNotification stored) {
        String name = actor == null ? "Alguien" : actor.username();
        int others = stored.actorCount() - 1;
        boolean several = others > 0;
        String who = several ? "%s y %d más".formatted(name, others) : name;
        String has = several ? "han" : "ha";
        String event = request.data().getOrDefault(NotificationRequest.DATA_EVENT_TITLE, "un plan");

        String title = switch (request.type()) {
            case FOLLOW -> "Nuevo seguidor";
            case FOLLOW_REQUEST -> "Solicitud de seguimiento";
            case FOLLOW_ACCEPTED, EVENT_JOIN_ACCEPTED -> "Solicitud aceptada";
            case EVENT_INVITE -> "Te han invitado";
            case EVENT_JOIN_REQUEST -> "Quieren unirse a tu plan";
            case PHOTO_LIKE -> "Me gusta";
            case PHOTO_COMMENT, POST_COMMENT -> "Nuevo comentario";
            case COMMENT_REPLY -> "Nueva respuesta";
            case MENTION -> "Te han mencionado";
            case PHOTO_TAG -> "Te han etiquetado";
            case ALBUM_REVEALED -> "Álbum revelado";
        };
        String body = switch (request.type()) {
            case FOLLOW -> name + " ha empezado a seguirte";
            case FOLLOW_REQUEST -> name + " quiere seguirte";
            case FOLLOW_ACCEPTED -> name + " ha aceptado tu solicitud";
            case EVENT_INVITE -> "%s te %s invitado a %s".formatted(who, has, event);
            case EVENT_JOIN_REQUEST -> "%s %s pedido unirse a %s".formatted(who, has, event);
            case EVENT_JOIN_ACCEPTED -> "Ya estás dentro de " + event;
            case PHOTO_LIKE -> "A %s %s gusta tu foto".formatted(who, several ? "les" : "le");
            case PHOTO_COMMENT -> "%s %s comentado tu foto".formatted(who, has);
            case POST_COMMENT -> "%s %s comentado tu publicación".formatted(who, has);
            case COMMENT_REPLY -> "%s %s respondido a tu comentario".formatted(who, has);
            case MENTION -> "%s te %s mencionado en un comentario".formatted(who, has);
            case PHOTO_TAG -> "%s te %s etiquetado en una foto".formatted(who, has);
            case ALBUM_REVEALED -> "Ya puedes ver las fotos de " + event;
        };
        // Solo claves fijas: FCM rechaza algunas ("from", "gcm...") y con ellas el token parecería no válido
        Map<String, String> data = new HashMap<>(Map.of("type", request.type().key(), "notificationId",
                stored.id().toString(), "entityType", request.entityType().key(), "entityId",
                request.entityId().toString()));
        // Al tocar el push de un comentario hay que saber en qué publicación está
        for (String key : List.of(NotificationRequest.DATA_POST_ID, NotificationRequest.DATA_THREAD_ID)) {
            if (request.data().containsKey(key)) {
                data.put(key, request.data().get(key));
            }
        }
        return new PushMessage(title, body, data, request.type().key() + ":" + request.entityId());
    }

    static PushMessage ofChat(ChatMessage message, PublicUser sender, Event event) {
        String body = message.getMessageType() == ChatMessageType.EXPENSE
                ? "%s ha añadido un gasto: %s".formatted(sender.username(), shorten(message.getBody()))
                : "%s: %s".formatted(sender.username(), shorten(message.getBody()));
        return new PushMessage(event.getTitle(), body,
                Map.of("type", "chat", "entityType", "event", "entityId", event.getId().toString()), null);
    }

    /** Por code points: no parte un emoji por la mitad. */
    static String shorten(String text) {
        if (text.codePointCount(0, text.length()) <= MAX_CHAT_PREVIEW) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, MAX_CHAT_PREVIEW)) + "…";
    }
}
