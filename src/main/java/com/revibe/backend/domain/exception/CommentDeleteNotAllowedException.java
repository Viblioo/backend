package com.revibe.backend.domain.exception;

/** Un comentario solo lo borra quien lo escribió o el autor de la publicación. 403. */
public class CommentDeleteNotAllowedException extends RuntimeException {

    public CommentDeleteNotAllowedException() {
        super("Solo quien lo escribió o el autor de la publicación pueden borrar este comentario");
    }
}
