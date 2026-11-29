package com.revibe.backend.application.ports.input.auth;

/**
 * @param secret
 *            secreto en Base32, para teclearlo a mano en la app si no se puede escanear el QR
 * @param otpauthUri
 *            URI otpauth:// que se pinta como QR
 */
public record TwoFactorSetup(String secret, String otpauthUri) {

    @Override
    public String toString() {
        return "TwoFactorSetup[]";
    }
}
