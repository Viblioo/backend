package com.revibe.backend.domain.exception;

/** Solo quien subió la foto o un organizador del evento la pueden borrar. 403. */
public class PhotoDeleteNotAllowedException extends RuntimeException {

    public PhotoDeleteNotAllowedException() {
        super("Solo quien subió la foto o un organizador puede borrarla");
    }
}
