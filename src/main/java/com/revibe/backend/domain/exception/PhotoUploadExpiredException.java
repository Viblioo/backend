package com.revibe.backend.domain.exception;

/** Se confirma una subida que ya caducó (se pidió hace más de revibe.album.pending-ttl). 410. */
public class PhotoUploadExpiredException extends RuntimeException {

    public PhotoUploadExpiredException() {
        super("La subida ha caducado: vuelve a subir la foto");
    }
}
