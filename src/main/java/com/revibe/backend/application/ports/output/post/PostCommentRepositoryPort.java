package com.revibe.backend.application.ports.output.post;

import com.revibe.backend.domain.model.PostComment;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.lang.Nullable;

public interface PostCommentRepositoryPort {

    /**
     * Inserta el comentario. Devuelve lo guardado, con id y fecha. Lanza CommentNotFoundException si es una respuesta y
     * el comentario se ha borrado mientras tanto.
     */
    PostComment save(PostComment comment);

    Optional<PostComment> findById(UUID commentId);

    /** Como findById, pero solo si {@code viewerId} puede verlo (mismas reglas que findPage). */
    Optional<PostComment> findVisible(UUID commentId, UUID viewerId);

    /** Lo borra con sus respuestas. */
    void delete(UUID commentId);

    /**
     * Comentarios que abren hilo (sin las respuestas) de la publicación en orden de conversación, del más antiguo al
     * más reciente por (createdAt, id), empezando después de {@code after} (null = desde el principio). Solo de autores
     * ACTIVE y sin nadie con un bloqueo con {@code viewerId} en ningún sentido.
     */
    List<PostComment> findPage(UUID postId, UUID viewerId, @Nullable
    PostCursor after, int limit);

    /** Respuestas de un comentario, con el mismo orden y las mismas reglas que findPage. */
    List<PostComment> findReplies(UUID parentId, UUID viewerId, @Nullable
    PostCursor after, int limit);

    /** Da like. Si ya lo tenía no cambia nada. Lanza CommentNotFoundException si se ha borrado mientras tanto. */
    void like(UUID commentId, UUID userId);

    /** Quita el like. Si no lo tenía no cambia nada. */
    void unlike(UUID commentId, UUID userId);

    /**
     * Likes y respuestas de cada comentario, en una consulta. Un comentario que no exista no viene en el mapa. Mapa
     * vacío si {@code commentIds} está vacía.
     */
    Map<UUID, CommentStats> findStats(Collection<UUID> commentIds, UUID viewerId);
}
