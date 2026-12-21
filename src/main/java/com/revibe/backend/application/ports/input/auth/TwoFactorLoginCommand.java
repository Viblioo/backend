package com.revibe.backend.application.ports.input.auth;

import org.jspecify.annotations.Nullable;

/**
 * @param code
 *            código de 6 cifras de la app de autenticación o un código de respaldo
 * @param deviceName
 *            nombre del dispositivo, para la lista de sesiones activas; puede ser null
 */
public record TwoFactorLoginCommand(String challengeToken, String code, String clientIp, @Nullable
String deviceName) {

    public TwoFactorLoginCommand(String challengeToken, String code, String clientIp) {
        this(challengeToken, code, clientIp, null);
    }

    @Override
    public String toString() {
        return "TwoFactorLoginCommand[clientIp=%s]".formatted(clientIp);
    }
}
