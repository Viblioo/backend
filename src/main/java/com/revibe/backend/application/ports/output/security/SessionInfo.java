package com.revibe.backend.application.ports.output.security;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Una sesión abierta vista por su dueño. Nunca lleva el token.
 *
 * @param id
 *            identificador público de la sesión (un trozo del hash del token): sirve para cerrarla
 * @param lastUsedAt
 *            última petición hecha con ella; null en sesiones de antes de guardar estos datos
 */
public record SessionInfo(String id, @Nullable
String deviceName, @Nullable
String ip, @Nullable
Instant createdAt,
        @Nullable
        Instant lastUsedAt) {
}
