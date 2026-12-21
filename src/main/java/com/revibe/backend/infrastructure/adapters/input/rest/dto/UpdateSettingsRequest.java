package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;

/** Body de PATCH /api/v1/users/me/settings. Los campos que no vienen no se cambian. */
public record UpdateSettingsRequest(

        @Schema(description = "Código de idioma: 'es', 'en', 'en-GB'...", example = "en") @Pattern(regexp = "[a-z]{2}(-[A-Z]{2})?", message = "Código de idioma no válido (p. ej. es, en, en-GB)")
        String language,

        @Schema(description = "Qué push se reciben. Claves: chat y los tipos de GET /notifications (follow, event_invite, photo_like...). Un tipo que no aparece está activado; desactivado no manda push, pero sí sale en la actividad. Solo cambian los tipos que vengan; el resto se quedan como estaban", example = "{\"photo_like\": false}") @Size(max = 50)
        Map<@NotBlank @Size(max = 40) String, @NotNull Boolean> notificationPrefs) {
}
