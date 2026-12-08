package com.revibe.backend.domain.model;

import java.util.Locale;

/**
 * Reglas de las keys del almacén. Todo lo que cuelga de events/ es del álbum secreto y lo genera el servidor: si el
 * cliente pudiera poner una de esas keys como portada, el backend le firmaría la foto nítida antes de tiempo.
 */
public final class StorageKeys {

    private StorageKeys() {
    }

    /** Una key que manda el cliente (portada...) solo vale si no toca el espacio del álbum ni intenta salirse. */
    public static boolean isAllowedClientKey(String key) {
        if (key == null || key.isBlank()) {
            return true; // sin portada
        }
        String normalized = key.strip().toLowerCase(Locale.ROOT);
        return !normalized.startsWith("events/")
                && !normalized.startsWith("/")
                && !normalized.contains("..")
                && !normalized.contains("\\")
                && !normalized.contains("//");
    }
}
