package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Borra ficheros del almacén cuando la BD ya lo ha confirmado. Si el almacén falla solo se avisa en el log: la foto ya
 * no sale en ningún sitio y el fichero huérfano no hace daño.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoredFileRemover {

    private final FileStoragePort fileStorage;

    public void removeAfterCommit(String key) {
        AfterCommit.run(() -> removeNow(key));
    }

    /** true si se borró (o ya no estaba). */
    public boolean removeNow(String key) {
        try {
            fileStorage.delete(key);
            return true;
        } catch (RuntimeException e) {
            log.warn("No se pudo borrar {} del almacén", key, e);
            return false;
        }
    }
}
