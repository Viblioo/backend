package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.output.post.PostCursor;
import java.util.UUID;
import org.springframework.lang.Nullable;

/** Comentarios de una publicación. Para todo hace falta poder verla. */
public interface PostCommentUseCase {

    /**
     * Comenta la publicación o, con {@code replyToId}, responde a uno de sus comentarios. Responder a una respuesta la
     * añade al mismo hilo.
     */
    CommentView add(UUID postId, UUID userId, String body, @Nullable
    UUID replyToId);

    /**
     * Los que abren hilo, sin las respuestas. Del más antiguo al más reciente. {@code limit} null para el valor por
     * defecto.
     */
    CommentPage list(UUID postId, UUID userId, @Nullable
    PostCursor after, @Nullable
    Integer limit);

    /** Las respuestas de un comentario, del más antiguo al más reciente. */
    CommentPage listReplies(UUID postId, UUID commentId, UUID userId, @Nullable
    PostCursor after, @Nullable
    Integer limit);

    /** Da like a un comentario o a una respuesta que puede ver. Repetirlo no cuenta dos veces. Devuelve cómo queda. */
    PostLikeView like(UUID postId, UUID commentId, UUID userId);

    /** Quita el like. Sin like no hace nada. */
    PostLikeView unlike(UUID postId, UUID commentId, UUID userId);

    /** Lo borra quien lo escribió o el autor de la publicación. Con él se van sus respuestas. */
    void delete(UUID postId, UUID commentId, UUID userId);
}
