package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.input.user.UserCardView;
import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Un comentario tal como lo ve un usuario concreto.
 *
 * @param parentId
 *            el comentario que abre el hilo; null si no es una respuesta
 * @param replyCount
 *            respuestas que puede ver quien mira; siempre 0 en una respuesta
 * @param canDelete
 *            si quien mira puede borrarlo (lo escribió él o es el autor de la publicación)
 */
public record CommentView(UUID id, @Nullable
UUID parentId, UserCardView author, String body, Instant createdAt, long replyCount, boolean canDelete) {

    @Override
    public String toString() {
        return "CommentView[id=%s]".formatted(id);
    }
}
