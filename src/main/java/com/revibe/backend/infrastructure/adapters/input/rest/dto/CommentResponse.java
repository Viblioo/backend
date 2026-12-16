package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.CommentView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Un comentario de una publicación. */
public record CommentResponse(
        UUID id,
        UserCardResponse author,
        String body,
        Instant createdAt,
        @Schema(description = "Si puedes borrarlo: lo escribiste tú o la publicación es tuya")
        boolean canDelete) {

    public static CommentResponse from(CommentView view) {
        return new CommentResponse(view.id(), UserCardResponse.from(view.author()), view.body(), view.createdAt(),
                view.canDelete());
    }

    @Override
    public String toString() {
        return "CommentResponse[id=%s]".formatted(id);
    }
}
