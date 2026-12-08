package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.album.GalleryPhotoView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Una foto de la galería. */
public record GalleryPhotoResponse(
        UUID id,
        UserCardResponse uploader,
        int width,
        int height,
        @Schema(description = "Versión borrosa; la galería la pinta mientras url sea null")
        String blurHash,
        @Schema(description = "URL firmada de la foto real. null hasta que acaba el plan, para todos (también para quien la subió). Usa id como clave de caché: la URL cambia en cada petición")
        String url,
        int likeCount,
        int commentCount,
        boolean likedByMe,
        @Schema(description = "La subiste tú (puedes borrarla)")
        boolean mine,
        Instant uploadedAt) {

    public static GalleryPhotoResponse from(GalleryPhotoView view) {
        return new GalleryPhotoResponse(view.id(), UserCardResponse.from(view.uploader()), view.width(),
                view.height(), view.blurHash(), view.url(), view.likeCount(), view.commentCount(), view.likedByMe(),
                view.mine(), view.uploadedAt());
    }

    @Override
    public String toString() {
        return "GalleryPhotoResponse[id=%s]".formatted(id);
    }
}
