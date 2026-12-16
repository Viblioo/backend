package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * PATCH del perfil: solo se cambia lo que viene. lastName y bio vacíos ("") se quitan. Las reglas finas (formato del
 * username, caracteres) las comprueba el servicio; aquí solo se corta lo que es claramente demasiado largo.
 */
public record UpdateProfileRequest(
        @Size(max = 50)
        String firstName,
        @Size(max = 80)
        String lastName,
        @Schema(description = "Hasta 160 caracteres. \"\" la quita") @Size(max = 320)
        String bio,
        @Schema(description = "3 a 30: letras, números, '_' o '.'. Una vez cada 14 días") @Size(max = 30)
        String username) {
}
