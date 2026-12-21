package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.domain.model.Photo;

/**
 * Paso 3 de la subida (el 2 es el PUT al almacén): comprobar el fichero y meter la foto en la galería. Idempotente: si
 * ya estaba confirmada devuelve la misma foto.
 */
public interface ConfirmPhotoUploadUseCase {

    Photo confirm(ConfirmPhotoUploadCommand command);
}
