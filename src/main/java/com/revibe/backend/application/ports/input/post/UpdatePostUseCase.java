package com.revibe.backend.application.ports.input.post;

/** Editar una publicación: solo el autor. El evento no cambia; las fotos nuevas tienen que ser de su álbum. */
public interface UpdatePostUseCase {

    PostView update(UpdatePostCommand command);
}
