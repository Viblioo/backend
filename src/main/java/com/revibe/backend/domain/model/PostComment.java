package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.CommentDeleteNotAllowedException;
import com.revibe.backend.domain.exception.InvalidPostDataException;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.lang.Nullable;

/**
 * Un comentario de una publicación (tabla post_comment). Las respuestas van a un solo nivel: las de un hilo cuelgan
 * todas del comentario que lo abre, también las que contestan a otra respuesta.
 */
@Getter
@AllArgsConstructor
public class PostComment {

    public static final int MAX_BODY_LENGTH = 1000; // post_comment.body es VARCHAR(1000)

    private UUID id; // lo genera la BD; null hasta guardar
    private UUID postId;
    private UUID authorId;
    @Nullable
    private UUID parentId; // el comentario que abre el hilo; null si es ese
    private String body;
    private Instant createdAt; // null hasta guardar

    public static PostComment create(UUID postId, UUID authorId, String body) {
        return create(postId, authorId, null, body);
    }

    /** Una respuesta a este comentario, en su mismo hilo. */
    public PostComment reply(UUID replierId, String replyBody) {
        return create(postId, replierId, threadId(), replyBody);
    }

    /** El comentario que abre el hilo: este mismo si no es una respuesta. */
    public UUID threadId() {
        return parentId == null ? id : parentId;
    }

    public boolean isReply() {
        return parentId != null;
    }

    private static PostComment create(UUID postId, UUID authorId, @Nullable
    UUID parentId, String body) {
        String stripped = body == null ? "" : body.strip();
        if (stripped.isEmpty()) {
            throw new InvalidPostDataException("body", "El comentario no puede estar vacío");
        }
        if (stripped.length() > MAX_BODY_LENGTH) {
            throw new InvalidPostDataException("body",
                    "El comentario admite como mucho " + MAX_BODY_LENGTH + " caracteres");
        }
        return new PostComment(null, postId, authorId, parentId, stripped, null);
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
