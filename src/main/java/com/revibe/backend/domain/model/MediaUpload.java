package com.revibe.backend.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Lo que la app declara de una foto o un vídeo antes de recibir la URL de subida. Lo valida PhotoUploadRules.
 *
 * @param contentType
 *            tipo MIME del fichero (image/... o video/mp4)
 * @param sizeBytes
 *            tamaño exacto en bytes; la URL firmada obliga a que coincida
 * @param durationMs
 *            solo vídeos: duración que dice la app; al confirmar se comprueba con la del fichero
 * @param posterContentType
 *            solo vídeos: tipo de la portada (un fotograma en JPEG o WebP)
 * @param posterSizeBytes
 *            solo vídeos: tamaño exacto de la portada
 * @param capturedAt
 *            cuándo se hizo con la cámara de la app; tiene que ser durante el plan y reciente
 */
public record MediaUpload(String contentType, long sizeBytes, @Nullable
Integer durationMs, @Nullable
String posterContentType, @Nullable
Long posterSizeBytes, @Nullable
Instant capturedAt) {

    public static MediaUpload photo(String contentType, long sizeBytes, @Nullable
    Instant capturedAt) {
        return new MediaUpload(contentType, sizeBytes, null, null, null, capturedAt);
    }
}
