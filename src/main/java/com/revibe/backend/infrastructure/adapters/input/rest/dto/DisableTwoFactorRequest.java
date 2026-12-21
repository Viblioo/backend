package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body de POST /users/me/2fa/disable. */
public record DisableTwoFactorRequest(
        @NotBlank @Size(max = 200)
        String password,
        @Schema(description = "Código de 6 cifras de la app o un código de respaldo") @NotBlank @Size(max = 20)
        String code) {

    @Override
    public String toString() {
        return "DisableTwoFactorRequest[]";
    }
}
