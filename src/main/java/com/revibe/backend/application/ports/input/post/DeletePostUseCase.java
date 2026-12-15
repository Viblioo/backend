package com.revibe.backend.application.ports.input.post;

/** Borrar una publicación: solo el autor. Las fotos siguen en el álbum del plan. */
public interface DeletePostUseCase {

    void delete(DeletePostCommand command);
}
