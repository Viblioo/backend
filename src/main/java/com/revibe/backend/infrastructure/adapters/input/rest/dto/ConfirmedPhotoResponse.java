package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.Photo;
import java.time.Instant;
import java.util.UUID;

/** La foto ya está en la galería (borrosa hasta que acabe el plan). Sin URL: no se entrega antes de tiempo. */
public record ConfirmedPhotoResponse(UUID id, int width, int height, String blurHash, Instant uploadedAt) {

    public static ConfirmedPhotoResponse from(Photo photo) {
        return new ConfirmedPhotoResponse(photo.getId(), photo.getWidth(), photo.getHeight(), photo.getBlurHash(),
                photo.getUploadedAt());
    }
}
