package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Body de POST /api/v1/users/me/2fa/enable. */
public record TwoFactorCodeRequest(

        @Schema(description = "Código de 6 cifras que muestra la app de autenticación", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Pattern(regexp = "\\d{6}", message = "Tiene que ser de 6 cifras")
        String code) {
}
