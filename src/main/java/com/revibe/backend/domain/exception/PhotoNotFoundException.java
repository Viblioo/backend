package com.revibe.backend.domain.exception;

/**
 * La foto no existe, es de otro evento, está borrada o no es tuya para confirmarla. Todo da 404 para no revelar fotos
 * ajenas.
 */
public class PhotoNotFoundException extends RuntimeException {

    public PhotoNotFoundException() {
        super("Foto no encontrada");
    }
}
