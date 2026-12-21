package com.revibe.backend.application.ports.input.album;

import java.util.List;

/** Paso 1 de la subida: reservar fotos y recibir una URL firmada por cada una, en el mismo orden que se pidieron. */
public interface RequestPhotoUploadUseCase {

    List<PhotoUploadTicket> request(RequestPhotoUploadCommand command);
}
