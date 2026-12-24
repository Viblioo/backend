package com.revibe.backend.application.ports.output.post;

import com.revibe.backend.domain.model.Post;
import java.util.List;
import java.util.UUID;
import org.springframework.lang.Nullable;

/** Listados de publicaciones. */
public interface PostQueryPort {

    /**
     * La feed de {@code viewerId}: sus publicaciones y las de quien sigue, de la más reciente a la más antigua por
     * (createdAt, id), empezando después de {@code after} (null = desde arriba). Solo autores ACTIVE, sin nadie con un
     * bloqueo con él en ningún sentido, y solo publicaciones a las que les queda alguna foto en el álbum.
     */
    List<Post> findFeed(UUID viewerId, @Nullable
    PostCursor after, int limit);

    /**
     * Las publicaciones de {@code authorId}, en el mismo orden y con el mismo cursor que la feed. Solo las que tienen
     * alguna foto en el álbum. No comprueba quién mira: eso lo hace antes el servicio.
     */
    List<Post> findByAuthor(UUID authorId, @Nullable
    PostCursor after, int limit);
}
