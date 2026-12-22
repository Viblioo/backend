package com.revibe.backend.domain.exception;

/** Demasiadas subidas a medias de una persona a la vez. 429. No hay límite de fotos ni vídeos por álbum. */
public class AlbumLimitExceededException extends RuntimeException {

    private AlbumLimitExceededException(String message) {
        super(message);
    }

    public static AlbumLimitExceededException tooManyPending(int max) {
        return new AlbumLimitExceededException(
                "Tienes demasiadas fotos o vídeos subiéndose a la vez (máximo " + max + "): espera a que terminen");
    }
}
