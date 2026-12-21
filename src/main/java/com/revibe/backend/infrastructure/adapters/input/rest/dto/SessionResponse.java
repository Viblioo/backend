package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.account.SessionView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record SessionResponse(
        @Schema(description = "Para cerrarla con DELETE /users/me/sessions/{id}")
        String id,
        @Schema(description = "Nombre del móvil (cabecera X-Device-Name al hacer login) o su User-Agent")
        String deviceName,
        String ip,
        Instant createdAt,
        Instant lastUsedAt,
        @Schema(description = "Es la sesión de este dispositivo")
        boolean current) {

    public static SessionResponse from(SessionView view) {
        var s = view.session();
        return new SessionResponse(s.id(), s.deviceName(), s.ip(), s.createdAt(), s.lastUsedAt(), view.current());
    }
}
