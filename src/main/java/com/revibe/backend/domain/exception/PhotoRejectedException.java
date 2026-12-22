package com.revibe.backend.domain.exception;

/**
 * Lo que se subió no coincide con lo pedido (tamaño o tipo) o no es un vídeo válido (duración, portada). Queda
 * rechazado y se borra. 422.
 */
public class PhotoRejectedException extends RuntimeException {

    public PhotoRejectedException() {
        super("Lo que has subido no coincide con lo que se pidió subir o no es válido");
    }
}
