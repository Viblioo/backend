package com.revibe.backend.application.ports.output.storage;

import java.time.Instant;
import java.util.Map;

/**
 * Lo que necesita la app para subir un fichero sin pasar por el backend.
 *
 * @param url
 *            URL firmada; es una credencial temporal, no va a los logs
 * @param method
 *            siempre "PUT"
 * @param headers
 *            cabeceras que la app tiene que mandar tal cual (Content-Type); forman parte de la firma
 * @param expiresAt
 *            a partir de aquí la URL ya no sirve
 */
public record PresignedUpload(String url, String method, Map<String, String> headers, Instant expiresAt) {

    public PresignedUpload {
        headers = Map.copyOf(headers);
    }

    @Override
    public String toString() {
        return "PresignedUpload[method=%s, expiresAt=%s]".formatted(method, expiresAt);
    }
}
