package com.revibe.backend.application.ports.input.post;

import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una foto de una publicación.
 *
 * @param url
 *            URL firmada de la foto; cambia en cada petición, usa id como clave de caché
 */
public record PostPhotoView(UUID id, int width, int height, String blurHash, @Nullable
String url) {

    @Override
    public String toString() {
        return "PostPhotoView[id=%s]".formatted(id);
    }
}
