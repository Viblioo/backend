package com.revibe.backend.domain.exception;

/** Ya la ha cerrado un moderador. 409. */
public class ReportAlreadyResolvedException extends RuntimeException {

    public ReportAlreadyResolvedException() {
        super("Esta denuncia ya está resuelta");
    }
}
