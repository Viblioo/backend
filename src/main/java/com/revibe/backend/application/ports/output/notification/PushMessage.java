package com.revibe.backend.application.ports.output.notification;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * @param data
 *            para que la app sepa qué abrir al tocarlo
 * @param replaceKey
 *            un push nuevo con la misma clave sustituye al anterior en el móvil; null para que se apilen
 */
public record PushMessage(String title, String body, Map<String, String> data, @Nullable
String replaceKey) {

    // Puede llevar el texto de un chat: que no salga en los logs
    @Override
    public String toString() {
        return "PushMessage[data=%s]".formatted(data);
    }
}
