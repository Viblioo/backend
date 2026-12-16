package com.revibe.backend.application.service.media;

import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.StoredObject;
import com.revibe.backend.application.service.album.StoredFileRemover;
import com.revibe.backend.domain.exception.InvalidPhotoException;
import com.revibe.backend.domain.exception.PhotoRejectedException;
import com.revibe.backend.domain.exception.PhotoUploadNotCompletedException;
import com.revibe.backend.domain.model.MediaKind;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Subidas de imágenes sueltas (avatar...) con URL firmada, igual que el álbum: la app pide URL, sube directamente al
 * almacén y luego confirma la key. Aquí no hay fila en la BD hasta confirmar: lo que se sube y no se confirma queda
 * huérfano en el almacén (se puede limpiar con una regla de caducidad del bucket sobre avatars/).
 */
@Component
@RequiredArgsConstructor
public class MediaUploads {

    private final FileStoragePort fileStorage;
    private final StoredFileRemover fileRemover;

    /** Valida tipo y tamaño y devuelve una key nueva del usuario con su URL firmada. */
    public MediaUpload request(MediaKind kind, UUID ownerId, String contentType, long sizeBytes) {
        String type = kind.validate(contentType, sizeBytes);
        String key = kind.newKey(ownerId, UUID.randomUUID(), type);
        return new MediaUpload(key, fileStorage.createUploadUrl(key, type, sizeBytes));
    }

    /**
     * Comprueba que la key es del usuario y que el fichero está subido y es válido. Si lo subido no vale, lo borra.
     *
     * @throws InvalidPhotoException
     *             la key no es de este usuario o de este tipo
     * @throws PhotoUploadNotCompletedException
     *             todavía no está en el almacén
     * @throws PhotoRejectedException
     *             no es una imagen admitida o pasa del tamaño máximo
     */
    public void verify(MediaKind kind, UUID ownerId, String key) {
        if (!kind.belongsTo(key, ownerId)) {
            throw new InvalidPhotoException("key", "Esa imagen no es tuya o no es de este tipo");
        }
        StoredObject stored = fileStorage.stat(key).orElseThrow(PhotoUploadNotCompletedException::new);
        try {
            kind.validate(stored.contentType(), stored.sizeBytes());
        } catch (InvalidPhotoException e) {
            fileRemover.removeNow(key);
            throw new PhotoRejectedException();
        }
    }

    /** Borra el fichero cuando la transacción se confirme. */
    public void removeAfterCommit(String key) {
        fileRemover.removeAfterCommit(key);
    }
}
