package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Photo;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * La foto o el vídeo ya está en la galería (borroso hasta que acabe el plan). Sin URL: no se entrega antes de tiempo.
 */
public record ConfirmedPhotoResponse(
        UUID id,
        @Schema(description = "photo o video", example = "photo")
        String mediaType,
        int width,
        int height,
        String blurHash,
        @Schema(description = "Solo vídeos: duración real leída del fichero, en milisegundos")
        Integer durationMs,
        Instant uploadedAt) {

    public static ConfirmedPhotoResponse from(Photo photo) {
        return new ConfirmedPhotoResponse(photo.getId(), photo.getMediaType().dbValue(), photo.getWidth(),
                photo.getHeight(), photo.getBlurHash(), photo.getDurationMs(), photo.getUploadedAt());
    }
}
