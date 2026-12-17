package com.revibe.backend.domain.exception;

/** Se quiere quitar el baneo a alguien que no existe o no está baneado. */
public class UserNotBannedException extends RuntimeException {

    public UserNotBannedException() {
        super("Ese usuario no está baneado");
    }
}
