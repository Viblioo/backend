package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.user.UserSettingsView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Map;

public record SettingsResponse(

        @Schema(description = "Idioma de la app y de los emails", example = "es")
        String language,

        @Schema(description = "Tipo de notificación -> activada. Un tipo que no aparece está activado", example = "{\"chat\": true, \"expenses\": false}")
        Map<String, Boolean> notificationPrefs,

        @Schema(description = "Si la verificación en dos pasos está activada. Se cambia en /users/me/2fa, no aquí")
        boolean twoFactorEnabled) {

    public static SettingsResponse from(UserSettingsView view) {
        return new SettingsResponse(view.settings().language(), view.settings().notificationPrefs(),
                view.twoFactorEnabled());
    }
}
