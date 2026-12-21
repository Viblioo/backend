package com.revibe.backend.domain.exception;

/** Nadie se denuncia a sí mismo ni denuncia lo suyo. 400. */
public class CannotReportOwnContentException extends RuntimeException {

    public CannotReportOwnContentException() {
        super("No puedes denunciarte a ti ni denunciar algo tuyo");
    }
}
