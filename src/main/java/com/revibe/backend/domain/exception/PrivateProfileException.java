package com.revibe.backend.domain.exception;

/** Cuenta privada que no sigues: no puedes ver sus seguidores, seguidos ni su contenido. 403. */
public class PrivateProfileException extends RuntimeException {

    public PrivateProfileException() {
        super("Esta cuenta es privada: síguela para ver su contenido");
    }
}
