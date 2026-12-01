package com.revibe.backend.domain.exception;

/** 409: la acción choca con el estado actual de la relación. */
public class SocialRelationConflictException extends RuntimeException {

    private SocialRelationConflictException(String message) {
        super(message);
    }

    public static SocialRelationConflictException requestAlreadySent() {
        return new SocialRelationConflictException("Ya hay una solicitud de seguimiento pendiente");
    }

    public static SocialRelationConflictException requestNotPending() {
        return new SocialRelationConflictException("La solicitud ya no está pendiente");
    }

    public static SocialRelationConflictException alreadyFollowing() {
        return new SocialRelationConflictException("Ya sigues a este usuario");
    }
}
