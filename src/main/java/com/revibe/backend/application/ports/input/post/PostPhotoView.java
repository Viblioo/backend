package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.domain.model.MediaType;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una foto o un vídeo de una publicación.
 *
 * @param url
 *            URL firmada de la foto o del MP4; cambia en cada petición, usa id como clave de caché
 * @param durationMs
 *            solo vídeos
 * @param posterUrl
 *            solo vídeos: URL firmada de su portada, para pintarla mientras carga o en la miniatura
 */
public record PostPhotoView(UUID id, MediaType mediaType, int width, int height, String blurHash, @Nullable
String url, @Nullable
Integer durationMs, @Nullable
String posterUrl) {

    @Override
    public String toString() {
        return "PostPhotoView[id=%s]".formatted(id);
    }
}
