package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.CommentDeleteNotAllowedException;
import com.revibe.backend.domain.exception.InvalidPostDataException;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Un comentario de una publicación (tabla post_comment). Sin respuestas: los comentarios van todos al mismo nivel. */
@Getter
@AllArgsConstructor
public class PostComment {

    public static final int MAX_BODY_LENGTH = 1000; // post_comment.body es VARCHAR(1000)

    private UUID id; // lo genera la BD; null hasta guardar
    private UUID postId;
    private UUID authorId;
    private String body;
    private Instant createdAt; // null hasta guardar

    public static PostComment create(UUID postId, UUID authorId, String body) {
        String stripped = body == null ? "" : body.strip();
        if (stripped.isEmpty()) {
            throw new InvalidPostDataException("body", "El comentario no puede estar vacío");
        }
        if (stripped.length() > MAX_BODY_LENGTH) {
            throw new InvalidPostDataException("body",
                    "El comentario admite como mucho " + MAX_BODY_LENGTH + " caracteres");
        }
        return new PostComment(null, postId, authorId, stripped, null);
    }

    /** Lo borra quien lo escribió o el autor de la publicación (que modera lo que se dice en ella). */
    public boolean canBeDeletedBy(UUID userId, UUID postAuthorId) {
        return authorId.equals(userId) || postAuthorId.equals(userId);
    }

    public void checkCanDelete(UUID userId, UUID postAuthorId) {
        if (!canBeDeletedBy(userId, postAuthorId)) {
            throw new CommentDeleteNotAllowedException();
        }
    }
}
