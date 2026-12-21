package com.revibe.backend.domain.exception;

/** Demasiadas subidas pendientes de una persona o álbum lleno. 429. */
public class AlbumLimitExceededException extends RuntimeException {

    private AlbumLimitExceededException(String message) {
        super(message);
    }

    public static AlbumLimitExceededException tooManyPending(int max) {
        return new AlbumLimitExceededException(
                "Tienes demasiadas fotos subiéndose a la vez (máximo " + max + "): espera a que terminen");
    }

    public static AlbumLimitExceededException albumFull(int max) {
        return new AlbumLimitExceededException("El álbum ya tiene el máximo de " + max + " fotos");
    }
}
