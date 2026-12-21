package com.revibe.backend.application.ports.input.auth;

import org.jspecify.annotations.Nullable;

/**
 * @param login
 *            username o email
 * @param clientIp
 *            IP desde la que se intenta, para el límite de intentos por IP
 * @param deviceName
 *            nombre del dispositivo, para la lista de sesiones activas; puede ser null
 */
public record LoginCommand(String login, String rawPassword, String clientIp, @Nullable
String deviceName) {

    public LoginCommand(String login, String rawPassword, String clientIp) {
        this(login, rawPassword, clientIp, null);
    }

    // Que la contraseña no acabe en los logs
    @Override
    public String toString() {
        return "LoginCommand[login=%s, clientIp=%s]".formatted(login, clientIp);
    }
}
