package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body de POST /api/v1/auth/login/2fa. */
public record TwoFactorLoginRequest(

        @Schema(description = "challengeToken de la respuesta 202 del login", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100)
        String challengeToken,

        @Schema(description = "Código de 6 cifras de la app de autenticación, o un código de respaldo (xxxxx-xxxxx)", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Pattern(regexp = "\\d{6}|[A-Za-z0-9]{5}-?[A-Za-z0-9]{5}", message = "Tiene que ser de 6 cifras o un código de respaldo")
        String code) {

    @Override
    public String toString() {
        return "TwoFactorLoginRequest[]";
    }
}
