package com.revibe.backend.domain.exception;

/** El usuario ve el evento pero no puede unirse (cancelado, ya empezado, solo amigos, solo invitados o expulsado). */
public class EventNotJoinableException extends RuntimeException {

    public EventNotJoinableException(String message) {
        super(message);
    }

    public static EventNotJoinableException cancelled() {
        return new EventNotJoinableException("El evento está cancelado");
    }

    public static EventNotJoinableException alreadyStarted() {
        return new EventNotJoinableException("El evento ya ha empezado");
    }

    public static EventNotJoinableException friendsOnly() {
        return new EventNotJoinableException("Solo los amigos del organizador pueden unirse a este evento");
    }

    public static EventNotJoinableException removed() {
        return new EventNotJoinableException("Te han expulsado de este evento y no puedes volver a unirte");
    }

    public static EventNotJoinableException inviteOnly() {
        return new EventNotJoinableException("Necesitas una invitación para unirte a este evento");
    }
}
