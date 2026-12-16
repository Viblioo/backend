package com.revibe.backend.application.ports.output.post;

import com.revibe.backend.domain.model.PostComment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.lang.Nullable;

public interface PostCommentRepositoryPort {

    /** Inserta el comentario. Devuelve lo guardado, con id y fecha. */
    PostComment save(PostComment comment);

    Optional<PostComment> findById(UUID commentId);

    void delete(UUID commentId);

    /**
     * Comentarios de la publicación en orden de conversación, del más antiguo al más reciente por (createdAt, id),
     * empezando después de {@code after} (null = desde el principio). Solo de autores ACTIVE y sin nadie con un bloqueo
     * con {@code viewerId} en ningún sentido.
     */
    List<PostComment> findPage(UUID postId, UUID viewerId, @Nullable
    PostCursor after, int limit);
}
