package com.revibe.backend.domain.exception;

/** El comentario no existe o no es de esa publicación. 404. */
public class CommentNotFoundException extends RuntimeException {

    public CommentNotFoundException() {
        super("El comentario no existe");
    }
}
