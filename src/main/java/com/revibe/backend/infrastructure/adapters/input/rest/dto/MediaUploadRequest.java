package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Qué imagen se va a subir: el tipo y el tamaño entran en la firma de la URL. */
public record MediaUploadRequest(
        @Schema(example = "image/jpeg") @NotBlank
        String contentType,
        @Schema(description = "Tamaño exacto en bytes del fichero que se va a subir") @NotNull @Positive
        Long sizeBytes) {
}
