package com.revibe.backend.application.event;

import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Pide avisar a alguien de algo. Es lo único que hay que usar desde otros módulos para generar notificaciones:
 *
 * <pre>
 * events.publishEvent(NotificationRequest.of(NotificationType.PHOTO_LIKE, photoOwnerId, likerId,
 *         NotificationEntityType.PHOTO, photoId));
 * </pre>
 *
 * Se publica con ApplicationEventPublisher dentro de la transacción del caso de uso. Si hace commit, en otro hilo se
 * guarda en la pantalla de actividad y se manda el push; si algo de eso falla, la acción no se entera. No hace falta
 * comprobar antes si es uno mismo, si hay bloqueo o las preferencias: ya se mira al entregarla.
 * <p>
 * Las que siguen sin leer con el mismo destinatario, tipo y entidad se juntan en una ("ana y 3 más"). Con varios
 * destinatarios se publica una por cada uno.
 *
 * @param fromUserId
 *            quién lo ha hecho; null si no es de nadie (p. ej. ALBUM_REVEALED)
 * @param entityId
 *            la cosa de la que va; decide qué se agrupa
 * @param data
 *            datos extra para la app (ver las constantes DATA_); se guardan y salen en GET /notifications. Nada privado
 */
public record NotificationRequest(NotificationType type, UUID toUserId, @Nullable
UUID fromUserId, NotificationEntityType entityType, UUID entityId, Map<String, String> data) {

    /** Título del plan. Si viene, sale en el texto del push de los tipos de plan y de álbum. */
    public static final String DATA_EVENT_TITLE = "eventTitle";
    /** Id del plan, para abrir una foto o un comentario (sus rutas cuelgan del plan). */
    public static final String DATA_EVENT_ID = "eventId";
    /** Id de la solicitud de seguimiento, para aceptarla o rechazarla desde la actividad. */
    public static final String DATA_REQUEST_ID = "requestId";

    /** Id de la publicación, para abrir uno de sus comentarios (sus rutas cuelgan de ella). */
    public static final String DATA_POST_ID = "postId";
    /** Id del comentario que abre el hilo, para enseñar sus respuestas. */
    public static final String DATA_THREAD_ID = "threadId";

    public NotificationRequest {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(toUserId, "toUserId");
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
        data = Map.copyOf(data);
    }

    /** Una notificacion de algo que no es un usuario (p. ej. ALBUM_REVEALED) */
    public static NotificationRequest of(NotificationType type, UUID toUserId, @Nullable
    UUID fromUserId, NotificationEntityType entityType, UUID entityId) {
        return new NotificationRequest(type, toUserId, fromUserId, entityType, entityId, Map.of());
    }

    /** Tipos sobre una persona (FOLLOW...): la entidad es quien lo hace, así que solo se agrupa consigo misma. */
    public static NotificationRequest fromUser(NotificationType type, UUID toUserId, UUID fromUserId) {
        return of(type, toUserId, fromUserId, NotificationEntityType.USER, fromUserId);
    }

    public NotificationRequest with(String key, String value) {
        var extended = new HashMap<>(data);
        extended.put(key, value);
        return new NotificationRequest(type, toUserId, fromUserId, entityType, entityId, extended);
    }
}
