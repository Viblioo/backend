package com.revibe.backend.domain.exception;

/** Se confirma una foto que todavía no está en el almacén. 409: la app puede reintentar. */
public class PhotoUploadNotCompletedException extends RuntimeException {

    public PhotoUploadNotCompletedException() {
        super("La foto todavía no se ha subido");
    }
}
