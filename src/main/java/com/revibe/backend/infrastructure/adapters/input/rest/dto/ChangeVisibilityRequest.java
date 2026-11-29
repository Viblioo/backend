package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Body de POST /api/v1/users/me/visibility. */
public record ChangeVisibilityRequest(

        // Boolean y no boolean: si falta el campo debe dar 400, no poner el perfil en público sin avisar
        @Schema(description = "true para perfil privado, false para perfil público", example = "true", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull
        Boolean isPrivate) {
}
