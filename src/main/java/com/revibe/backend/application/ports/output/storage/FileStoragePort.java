package com.revibe.backend.application.ports.output.storage;

import java.util.Optional;
import org.springframework.lang.Nullable;

/**
 * Acceso a los ficheros subidos (portadas, fotos del álbum...). Los casos de uso guardan keys y exponen URLs. El bucket
 * es privado: subir y descargar siempre va con URL firmada, nunca a través del backend.
 */
public interface FileStoragePort {

    /**
     * URL con la que el cliente puede descargar el fichero de {@code key}. Puede ser una URL firmada: no la metas en
     * logs. Devuelve null si la key es null o está vacía.
     */
    @Nullable
    String getUrl(@Nullable
    String key);

    /**
     * URL firmada para que el cliente suba directamente un fichero a {@code key}. La firma incluye el Content-Type y el
     * tamaño: si la app sube otra cosa, el almacén la rechaza.
     */
    PresignedUpload createUploadUrl(String key, String contentType, long sizeBytes);

    /** Tamaño y tipo de lo que hay guardado en {@code key} (HEAD). Vacío si no existe. */
    Optional<StoredObject> stat(String key);

    /**
     * Lee {@code length} bytes de {@code key} empezando en {@code offset} (GET con Range), sin descargar el resto.
     * Devuelve menos si el fichero se acaba antes, y vacío si el offset está fuera o el fichero no existe.
     */
    byte[] readRange(String key, long offset, int length);

    /** Borra el fichero. Si no existe no falla. */
    void delete(String key);
}
