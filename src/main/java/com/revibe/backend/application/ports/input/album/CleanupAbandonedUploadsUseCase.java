package com.revibe.backend.application.ports.input.album;

/** Borra subidas pedidas y nunca confirmadas (fila y fichero). Lo lanza un scheduler. */
public interface CleanupAbandonedUploadsUseCase {

    /** Devuelve cuántas ha limpiado. */
    int cleanup();
}
