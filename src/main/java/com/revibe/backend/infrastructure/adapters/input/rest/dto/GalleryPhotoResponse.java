package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.album.GalleryPhotoView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Una foto o un vídeo de la galería. */
public record GalleryPhotoResponse(
        UUID id,
        @Schema(description = "photo o video", example = "photo")
        String mediaType,
        UserCardResponse uploader,
        int width,
        int height,
        @Schema(description = "Versión borrosa; la galería la pinta mientras url sea null")
        String blurHash,
        @Schema(description = "URL firmada de la foto o el vídeo real. null hasta que acaba el plan, para todos (también para quien lo subió). Usa id como clave de caché: la URL cambia en cada petición")
        String url,
        @Schema(description = "Solo vídeos: duración en milisegundos. Viene también antes de revelar")
        Integer durationMs,
        @Schema(description = "Solo vídeos: URL firmada de la portada. null hasta que acaba el plan, igual que url")
        String posterUrl,
        int likeCount,
        int commentCount,
        boolean likedByMe,
        @Schema(description = "La subiste tú (puedes borrarla)")
        boolean mine,
        Instant uploadedAt) {

    public static GalleryPhotoResponse from(GalleryPhotoView view) {
        return new GalleryPhotoResponse(view.id(), view.mediaType().dbValue(), UserCardResponse.from(view.uploader()),
                view.width(), view.height(), view.blurHash(), view.url(), view.durationMs(), view.posterUrl(),
                view.likeCount(), view.commentCount(), view.likedByMe(), view.mine(), view.uploadedAt());
    }

    @Override
    public String toString() {
        return "GalleryPhotoResponse[id=%s]".formatted(id);
    }
}
