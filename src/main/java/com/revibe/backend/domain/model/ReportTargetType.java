package com.revibe.backend.domain.model;

import java.util.Locale;

/**
 * Qué se denuncia (report.target_type). En minúsculas en la BD y en la API. Los mensajes del chat no: son privados y los
 * gestiona el propio plan (echar a alguien o salirse).
 */
public enum ReportTargetType {
    USER, EVENT,
    /** Foto del álbum de un plan. En el álbum no hay comentarios. */
    PHOTO, POST,
    /** Comentario de una publicación (tabla post_comment). */
    POST_COMMENT;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ReportTargetType fromKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
