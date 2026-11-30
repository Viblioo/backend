package com.revibe.backend.application.ports.output.security;

import java.util.OptionalLong;

/** Códigos TOTP (RFC 6238): 6 cifras, cada 30 segundos, HMAC-SHA1. Lo que usan Google Authenticator, Authy, etc. */
public interface TotpPort {

    /** Secreto aleatorio nuevo, en Base32 (el formato que piden las apps). */
    String generateSecret();

    /** URI otpauth:// para pintar el QR que escanea la app. */
    String otpauthUri(String secret, String accountName);

    /**
     * Comprueba el código contra el intervalo actual y los dos vecinos (desfase de reloj del móvil). Devuelve el
     * intervalo con el que coincide, para poder impedir que se reutilice, o vacío si no coincide.
     */
    OptionalLong verify(String secret, String code);
}
