package com.revibe.backend.domain.exception;

/** No se pueden subir fotos al álbum ahora. Una factoría por motivo. 409. */
public class AlbumNotOpenException extends RuntimeException {

    private AlbumNotOpenException(String message) {
        super(message);
    }

    public static AlbumNotOpenException notStarted() {
        return new AlbumNotOpenException("El álbum se abre cuando empieza el plan");
    }

    public static AlbumNotOpenException ended() {
        return new AlbumNotOpenException("El plan ya ha terminado: el álbum está cerrado");
    }

    public static AlbumNotOpenException cancelled() {
        return new AlbumNotOpenException("El plan está cancelado");
    }
}
