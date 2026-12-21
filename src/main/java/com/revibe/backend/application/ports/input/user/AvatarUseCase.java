package com.revibe.backend.application.ports.input.user;

import java.util.UUID;

/**
 * Foto de perfil, en dos pasos como el álbum: pedir URL firmada, subir directamente al almacén y confirmar.
 */
public interface AvatarUseCase {

    /** URL firmada para subir la foto. 400 si el tipo o el tamaño no valen. */
    AvatarUploadTicket requestUpload(UUID userId, String contentType, long sizeBytes);

    /**
     * Pone como avatar el fichero ya subido a {@code key} y borra el anterior.
     *
     * @throws com.revibe.backend.domain.exception.InvalidPhotoException
     *             la key no es de un avatar suyo (400)
     * @throws com.revibe.backend.domain.exception.PhotoUploadNotCompletedException
     *             el fichero aún no está en el almacén (409)
     * @throws com.revibe.backend.domain.exception.PhotoRejectedException
     *             lo subido no es una imagen válida o es demasiado grande; se borra (422)
     */
    MyProfileView setAvatar(UUID userId, String key);

    /** Quita la foto de perfil. Sin foto no hace nada. */
    MyProfileView removeAvatar(UUID userId);
}
