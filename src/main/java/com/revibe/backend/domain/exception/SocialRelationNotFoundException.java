package com.revibe.backend.domain.exception;

/** 404: la relación social que se quiere tocar no existe (o no es tuya). */
public class SocialRelationNotFoundException extends RuntimeException {

    private SocialRelationNotFoundException(String message) {
        super(message);
    }

    /** También cuando existe pero no eres el que puede responderla/cancelarla: no se revela que existe. */
    public static SocialRelationNotFoundException followRequest() {
        return new SocialRelationNotFoundException("Solicitud de seguimiento no encontrada");
    }

    public static SocialRelationNotFoundException follow() {
        return new SocialRelationNotFoundException("No sigues a este usuario");
    }

    public static SocialRelationNotFoundException follower() {
        return new SocialRelationNotFoundException("Este usuario no te sigue");
    }
}
