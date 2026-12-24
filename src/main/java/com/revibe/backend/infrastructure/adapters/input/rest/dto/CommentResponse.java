package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.CommentView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Un comentario de una publicación. */
public record CommentResponse(
        UUID id,
        @Schema(description = "Si es una respuesta, el comentario que abre su hilo. null si no lo es")
        UUID parentId,
        UserCardResponse author,
        String body,
        Instant createdAt,
        long likeCount,
        @Schema(description = "Si le has dado like")
        boolean likedByMe,
        @Schema(description = "Cuántas respuestas tiene; se piden en /comments/{id}/replies. Siempre 0 en una respuesta")
        long replyCount,
        @Schema(description = "Si puedes borrarlo: lo escribiste tú o la publicación es tuya")
        boolean canDelete) {

    public static CommentResponse from(CommentView view) {
        return new CommentResponse(view.id(), view.parentId(), UserCardResponse.from(view.author()), view.body(),
                view.createdAt(), view.likeCount(), view.likedByMe(), view.replyCount(), view.canDelete());
    }

    @Override
    public String toString() {
        return "CommentResponse[id=%s]".formatted(id);
    }
}
