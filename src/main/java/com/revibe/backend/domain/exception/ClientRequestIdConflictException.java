package com.revibe.backend.domain.exception;

/**
 * El clientRequestId ya se usó para otra cosa (otro usuario u otro evento), o dos reintentos llegaron a la vez. 409: el
 * cliente puede reintentar y recibirá el que ya existe.
 */
public class ClientRequestIdConflictException extends RuntimeException {

    public ClientRequestIdConflictException() {
        super("Esa petición ya se ha procesado o se está procesando");
    }
}
