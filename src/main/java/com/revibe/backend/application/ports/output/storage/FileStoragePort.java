package com.revibe.backend.application.ports.output.storage;

import org.springframework.lang.Nullable;

/** Acceso a los ficheros subidos (portadas, fotos...). Los casos de uso guardan keys y exponen URLs. */
public interface FileStoragePort {

    /**
     * URL con la que el cliente puede descargar el fichero de {@code key}. Puede ser una URL firmada: no la metas en
     * logs. Devuelve null si la key es null o está vacía.
     */
    @Nullable
    String getUrl(@Nullable
    String key);
}
