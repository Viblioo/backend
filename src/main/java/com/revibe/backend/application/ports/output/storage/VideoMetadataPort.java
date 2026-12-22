package com.revibe.backend.application.ports.output.storage;

import java.util.OptionalInt;

/** Lee datos de un vídeo ya subido al almacén sin descargarlo entero. */
public interface VideoMetadataPort {

    /**
     * Duración en milisegundos del vídeo guardado en {@code key}. Vacío si no existe, no es un MP4 válido o no dice
     * cuánto dura.
     */
    OptionalInt durationMs(String key);
}
