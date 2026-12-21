package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body de DELETE /users/me. */
public record DeleteAccountRequest(
        @NotBlank @Size(max = 200)
        String password,
        @Schema(description = "Solo si tiene la 2FA activada: código de la app o de respaldo") @Size(max = 20)
        String code) {

    @Override
    public String toString() {
        return "DeleteAccountRequest[]";
    }
}
