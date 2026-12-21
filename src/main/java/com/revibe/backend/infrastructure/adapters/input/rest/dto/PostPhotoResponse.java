package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.PostPhotoView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Una foto de una publicación. */
public record PostPhotoResponse(
        UUID id,
        int width,
        int height,
        @Schema(description = "Versión borrosa para pintar mientras carga la foto")
        String blurHash,
        @Schema(description = "URL firmada de la foto. Usa id como clave de caché: la URL cambia en cada petición")
        String url) {

    public static PostPhotoResponse from(PostPhotoView view) {
        return view == null
                ? null
                : new PostPhotoResponse(view.id(), view.width(), view.height(), view.blurHash(), view.url());
    }

    @Override
    public String toString() {
        return "PostPhotoResponse[id=%s]".formatted(id);
    }
}
