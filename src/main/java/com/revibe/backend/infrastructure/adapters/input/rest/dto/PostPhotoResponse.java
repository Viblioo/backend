package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.PostPhotoView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Una foto o un vídeo de una publicación. */
public record PostPhotoResponse(
        UUID id,
        @Schema(description = "photo o video", example = "photo")
        String mediaType,
        int width,
        int height,
        @Schema(description = "Versión borrosa para pintar mientras carga")
        String blurHash,
        @Schema(description = "URL firmada de la foto o del vídeo (MP4). Usa id como clave de caché: la URL cambia en cada petición")
        String url,
        @Schema(description = "Solo vídeos: duración en milisegundos")
        Integer durationMs,
        @Schema(description = "Solo vídeos: URL firmada de la portada. null en las fotos")
        String posterUrl) {

    public static PostPhotoResponse from(PostPhotoView view) {
        return view == null
                ? null
                : new PostPhotoResponse(view.id(), view.mediaType().dbValue(), view.width(), view.height(),
                        view.blurHash(), view.url(), view.durationMs(), view.posterUrl());
    }

    @Override
    public String toString() {
        return "PostPhotoResponse[id=%s]".formatted(id);
    }
}
