package com.revibe.backend.application.ports.input.album;

import java.util.UUID;

/**
 * @param width
 *            ancho real de la foto subida, para maquetar la galería antes de revelarla
 * @param blurHash
 *            versión borrosa calculada por la app; es lo único que se enseña hasta endsAt
 */
public record ConfirmPhotoUploadCommand(UUID eventId, UUID photoId, UUID userId, int width, int height,
        String blurHash) {
}
