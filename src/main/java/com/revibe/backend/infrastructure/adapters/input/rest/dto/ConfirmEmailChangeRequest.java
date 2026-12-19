package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Body de POST /users/me/email/confirm. */
public record ConfirmEmailChangeRequest(
        @Schema(description = "Código de 6 cifras enviado al email nuevo", example = "123456") @NotBlank @Pattern(regexp = "\\d{6}", message = "Tiene que ser de 6 cifras")
        String code) {
}
