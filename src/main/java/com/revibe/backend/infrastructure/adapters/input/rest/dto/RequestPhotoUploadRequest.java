package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.album.PhotoFileSpec;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

/** Las fotos que la app quiere subir. El límite por petición (10) y el tamaño máximo los valida el dominio. */
public record RequestPhotoUploadRequest(
        @NotEmpty(message = "Hay que pedir al menos una foto")
        List<@Valid FileSpec> files) {

    public record FileSpec(
            @Schema(example = "image/jpeg", description = "image/jpeg, image/png, image/webp o image/heic") @NotBlank
            String contentType,

            @Schema(example = "2483120", description = "Tamaño exacto en bytes de lo que se va a subir") @NotNull @Positive
            Long sizeBytes) {
    }

    public List<PhotoFileSpec> toSpecs() {
        return files.stream().map(file -> new PhotoFileSpec(file.contentType(), file.sizeBytes())).toList();
    }
}
