package com.revibe.backend.domain.exception;

/** Lo que se quiere denunciar no existe o no lo puede ver quien denuncia. 404 en los dos casos. */
public class ReportTargetNotFoundException extends RuntimeException {

    public ReportTargetNotFoundException() {
        super("No encontramos lo que quieres denunciar");
    }
}
