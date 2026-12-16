package com.revibe.backend.application.ports.input.post;

/**
 * Publicar fotos de un plan. Solo un participante aceptado, cuando el álbum ya está revelado, y solo con fotos de ese
 * álbum.
 */
public interface CreatePostUseCase {

    PostView create(CreatePostCommand command);
}
