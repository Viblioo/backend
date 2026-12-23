package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.PostView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Una publicación. */
public record PostResponse(
        UUID id,
        UserCardResponse author,
        UUID eventId,
        String title,
        @Schema(description = "null si no tiene")
        String description,
        String placeName,
        BigDecimal lat,
        BigDecimal lon,
        @Schema(description = "La portada; también viene en photos. null solo si se han borrado del álbum todas las fotos")
        PostPhotoResponse cover,
        @Schema(description = "En el orden que eligió el autor. Las fotos borradas del álbum ya no salen")
        List<PostPhotoResponse> photos,
        long likeCount,
        long commentCount,
        @Schema(description = "Si le has dado like")
        boolean likedByMe,
        Instant createdAt,
        @Schema(description = "Última edición. No cambia con likes ni comentarios")
        Instant updatedAt) {

    public static PostResponse from(PostView view) {
        return new PostResponse(view.id(), UserCardResponse.from(view.author()), view.eventId(), view.title(),
                view.description(),
                view.placeName(), view.lat(), view.lon(), PostPhotoResponse.from(view.cover()),
                view.photos().stream().map(PostPhotoResponse::from).toList(), view.likeCount(), view.commentCount(),
                view.likedByMe(), view.createdAt(), view.updatedAt());
    }

    @Override
    public String toString() {
        return "PostResponse[id=%s]".formatted(id);
    }
}
