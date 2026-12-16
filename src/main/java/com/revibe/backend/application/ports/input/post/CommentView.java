package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.input.user.UserCardView;
import java.time.Instant;
import java.util.UUID;

/**
 * Un comentario tal como lo ve un usuario concreto.
 *
 * @param canDelete
 *            si quien mira puede borrarlo (lo escribió él o es el autor de la publicación)
 */
public record CommentView(UUID id, UserCardView author, String body, Instant createdAt, boolean canDelete) {

    @Override
    public String toString() {
        return "CommentView[id=%s]".formatted(id);
    }
}
