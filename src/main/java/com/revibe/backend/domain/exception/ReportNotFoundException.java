package com.revibe.backend.domain.exception;

/** No hay ninguna denuncia con ese id. 404. */
public class ReportNotFoundException extends RuntimeException {

    public ReportNotFoundException() {
        super("No encontramos esa denuncia");
    }
}
