package com.revibe.backend.application.ports.input.album;

/** Borrar una foto del álbum: quien la subió o un organizador. */
public interface DeletePhotoUseCase {

    void delete(DeletePhotoCommand command);
}
