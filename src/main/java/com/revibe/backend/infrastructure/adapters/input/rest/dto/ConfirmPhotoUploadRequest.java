package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.BlurHash;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Lo que la app sabe de la foto que acaba de subir. El formato del blurHash lo valida el dominio. */
public record ConfirmPhotoUploadRequest(
        @NotNull @Positive
        Integer width,

        @NotNull @Positive
        Integer height,

        @Schema(description = "BlurHash de la foto (https://blurha.sh), lo único que se enseña hasta que acaba el plan", example = "LEHV6nWB2yk8pyo0adR*.7kCMdnj") @NotBlank @Size(max = BlurHash.MAX_LENGTH)
        String blurHash) {
}
