package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.output.post.PostCursor;
import java.util.UUID;
import org.springframework.lang.Nullable;

/** Comentarios de una publicación. Para todo hace falta poder verla. */
public interface PostCommentUseCase {

    CommentView add(UUID postId, UUID userId, String body);

    /** Del más antiguo al más reciente. {@code limit} null para el valor por defecto. */
    CommentPage list(UUID postId, UUID userId, @Nullable
    PostCursor after, @Nullable
    Integer limit);

    /** Lo borra quien lo escribió o el autor de la publicación. */
    void delete(UUID postId, UUID commentId, UUID userId);
}
