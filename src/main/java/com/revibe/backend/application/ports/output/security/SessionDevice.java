package com.revibe.backend.application.ports.output.security;

import org.jspecify.annotations.Nullable;

/**
 * Desde dónde se abrió una sesión, para la lista de sesiones activas.
 *
 * @param name
 *            nombre del dispositivo que manda la app (cabecera X-Device-Name) o, si no, su User-Agent
 * @param ip
 *            IP del cliente al hacer login
 */
public record SessionDevice(@Nullable
String name, @Nullable
String ip) {

    public static final int NAME_MAX = 100;

    public SessionDevice {
        if (name != null) {
            name = name.strip();
            if (name.isEmpty()) {
                name = null;
            } else if (name.length() > NAME_MAX) {
                name = name.substring(0, NAME_MAX);
            }
        }
    }

    public static SessionDevice unknown() {
        return new SessionDevice(null, null);
    }
}
