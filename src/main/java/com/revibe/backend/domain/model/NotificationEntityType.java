package com.revibe.backend.domain.model;

import java.util.Locale;

/** Sobre qué es la notificación, para que la app sepa qué pantalla abrir. En minúsculas en la BD y en la API. */
public enum NotificationEntityType {
    USER, EVENT, PHOTO, COMMENT, POST;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static NotificationEntityType fromKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
