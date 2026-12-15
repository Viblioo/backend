package com.revibe.backend.application.ports.output.post;

import com.revibe.backend.domain.model.Post;
import java.util.Optional;
import java.util.UUID;

public interface PostRepositoryPort {

    /** Inserta (id null) o actualiza la publicación y sustituye sus fotos. Devuelve lo guardado, con id y fechas. */
    Post save(Post post);

    Optional<Post> findById(UUID postId);

    /** Borra la publicación y sus filas de post_photo. Las fotos siguen en el álbum. */
    void delete(UUID postId);
}
