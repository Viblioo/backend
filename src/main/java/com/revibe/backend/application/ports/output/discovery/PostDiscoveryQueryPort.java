package com.revibe.backend.application.ports.output.discovery;

import com.revibe.backend.domain.model.Post;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PostDiscoveryQueryPort {

    /**
     * Publicaciones desde {@code since} de cuentas públicas a las que {@code viewerId} no sigue, por likes y
     * comentarios, con ventaja para las recientes y las de gente a la que siguen los que él sigue. Sin las suyas, sin
     * autores no activos ni con un bloqueo con él, y solo si les queda alguna foto en el álbum.
     */
    List<Post> findExplore(UUID viewerId, Instant since, Instant now, int offset, int limit);
}
