package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.domain.model.MediaUpload;
import java.time.Instant;
import org.springframework.lang.Nullable;

/**
 * Una foto o un vídeo que la app quiere subir: lo que declara antes de tener la URL.
 *
 * @param durationMs
 *            solo vídeos
 * @param posterContentType
 *            solo vídeos: tipo de la portada
 * @param posterSizeBytes
 *            solo vídeos: tamaño exacto de la portada
 * @param capturedAt
 *            cuándo se hizo con la cámara de la app
 */
public record PhotoFileSpec(String contentType, long sizeBytes, @Nullable
Integer durationMs, @Nullable
String posterContentType, @Nullable
Long posterSizeBytes, @Nullable
Instant capturedAt) {

    /** Una foto (sin duración ni portada). */
    public static PhotoFileSpec photo(String contentType, long sizeBytes, @Nullable
    Instant capturedAt) {
        return new PhotoFileSpec(contentType, sizeBytes, null, null, null, capturedAt);
    }

    public MediaUpload toUpload() {
        return new MediaUpload(contentType, sizeBytes, durationMs, posterContentType, posterSizeBytes, capturedAt);
    }
}
