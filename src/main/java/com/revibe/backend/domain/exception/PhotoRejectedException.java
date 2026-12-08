package com.revibe.backend.domain.exception;

/** Lo que se subió no coincide con lo pedido (tamaño o tipo). La foto queda rechazada y se borra. 422. */
public class PhotoRejectedException extends RuntimeException {

    public PhotoRejectedException() {
        super("La foto subida no coincide con la que se pidió subir");
    }
}
