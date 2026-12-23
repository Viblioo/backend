package com.revibe.backend.domain.model;

import java.util.Locale;

/**
 * Tipos de notificación de la pantalla de actividad. En la base de datos, en la API y como clave de las preferencias
 * (user_settings.notif_prefs) se usa el nombre en minúsculas: {@link #key()}.
 */
public enum NotificationType {

    /** Alguien te sigue. Entidad: USER, quien te sigue. */
    FOLLOW(false),
    /** Alguien pide seguirte (cuenta privada). Entidad: USER, quien lo pide. */
    FOLLOW_REQUEST(false),
    /** Han aceptado tu solicitud de seguimiento. Entidad: USER, quien la acepta. */
    FOLLOW_ACCEPTED(false),
    /** Te invitan a un plan. Entidad: EVENT. */
    EVENT_INVITE(true),
    /** Alguien pide entrar en tu plan. Entidad: EVENT. */
    EVENT_JOIN_REQUEST(true),
    /** Han aceptado tu solicitud para entrar en un plan. Entidad: EVENT. */
    EVENT_JOIN_ACCEPTED(true),
    /** Me gusta en tu foto. Entidad: PHOTO. */
    PHOTO_LIKE(false),
    /** Comentario en tu foto. Entidad: PHOTO. */
    PHOTO_COMMENT(true),
    /** Comentario en tu publicación. Entidad: POST. */
    POST_COMMENT(true),
    /** Responden a tu comentario. Entidad: COMMENT, el tuyo. */
    COMMENT_REPLY(true),
    /** Te mencionan en un comentario. Entidad: COMMENT, el que te menciona. */
    MENTION(true),
    /** Te etiquetan en una foto. Entidad: PHOTO. */
    PHOTO_TAG(false),
    /** Ya se puede ver el álbum de un plan. Entidad: EVENT. Sin actor. */
    ALBUM_REVEALED(false);

    private final boolean pushOnRepeat;

    NotificationType(boolean pushOnRepeat) {
        this.pushOnRepeat = pushOnRepeat;
    }

    /**
     * Si la misma persona repite lo mismo y la anterior sigue sin leer, ¿se manda otro push? No en lo que se puede
     * poner y quitar (seguir, me gusta): sería una forma de molestar.
     */
    public boolean pushOnRepeat() {
        return pushOnRepeat;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static NotificationType fromKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
