package com.revibe.backend.domain.model;

import java.util.Map;
import java.util.UUID;

/**
 * Ajustes del usuario (tabla user_settings). Un usuario sin fila tiene los valores por defecto de la tabla.
 *
 * @param notificationPrefs
 *            tipo de notificación -> activada. Un tipo que no aparece está activado
 */
public record UserSettings(UUID userId, String language, Map<String, Boolean> notificationPrefs) {

    public static final String DEFAULT_LANGUAGE = "es";

    public UserSettings {
        notificationPrefs = Map.copyOf(notificationPrefs);
    }

    public static UserSettings defaults(UUID userId) {
        return new UserSettings(userId, DEFAULT_LANGUAGE, Map.of());
    }
}
