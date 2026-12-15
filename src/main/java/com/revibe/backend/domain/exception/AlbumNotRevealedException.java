package com.revibe.backend.domain.exception;

/** Las fotos del álbum aún no se ven (el plan no ha terminado), así que no se pueden publicar. 409. */
public class AlbumNotRevealedException extends RuntimeException {

    public AlbumNotRevealedException() {
        super("El álbum se revela cuando termina el plan: hasta entonces no se puede publicar");
    }
}
