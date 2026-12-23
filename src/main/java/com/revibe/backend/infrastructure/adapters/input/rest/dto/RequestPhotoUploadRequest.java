package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.album.PhotoFileSpec;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;

/**
 * Las fotos y vídeos que la app quiere subir. El límite por petición (10), los tamaños, la duración y la hora los
 * valida el dominio.
 */
public record RequestPhotoUploadRequest(
        @NotEmpty(message = "Hay que pedir al menos una foto o un vídeo")
        List<@Valid FileSpec> files) {

    public record FileSpec(
            @Schema(example = "image/jpeg", description = "Fotos: image/jpeg, image/png, image/webp o image/heic. Vídeos: video/mp4") @NotBlank
            String contentType,

            @Schema(example = "2483120", description = "Tamaño exacto en bytes de lo que se va a subir") @NotNull @Positive
            Long sizeBytes,

            @Schema(example = "2026-12-12T21:14:05Z", description = "Cuándo se hizo con la cámara de la app. Tiene que ser durante el plan y de hace menos de 10 minutos: no se aceptan fotos ni vídeos de la galería") @NotNull
            Instant capturedAt,

            @Schema(example = "12400", description = "Solo vídeos: duración en milisegundos (máximo 30 s). Al confirmar se comprueba con el fichero")
            Integer durationMs,

            @Schema(description = "Solo vídeos: la portada (un fotograma) que se sube junto al vídeo") @Valid
            PosterSpec poster) {
    }

    public record PosterSpec(
            @Schema(example = "image/jpeg", description = "image/jpeg o image/webp") @NotBlank
            String contentType,

            @Schema(example = "84211", description = "Tamaño exacto en bytes (máximo 2 MB)") @NotNull @Positive
            Long sizeBytes) {
    }

    public List<PhotoFileSpec> toSpecs() {
        return files.stream()
                .map(file -> new PhotoFileSpec(file.contentType(), file.sizeBytes(), file.durationMs(),
                        file.poster() == null ? null : file.poster().contentType(),
                        file.poster() == null ? null : file.poster().sizeBytes(), file.capturedAt()))
                .toList();
    }
}
