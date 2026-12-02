package com.revibe.backend.domain.exception;

import lombok.Getter;

/**
 * Mensaje o consulta del chat que no cumple las reglas. Mismo formato que InvalidEventDataException: el campo que falla
 * y el mensaje para el usuario.
 */
@Getter
public class InvalidChatMessageException extends RuntimeException {

    private final String field;

    public InvalidChatMessageException(String field, String message) {
        super(message);
        this.field = field;
    }

}
