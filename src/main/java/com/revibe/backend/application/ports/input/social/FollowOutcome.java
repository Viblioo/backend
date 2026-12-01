package com.revibe.backend.application.ports.input.social;

/** Qué ha pasado al pulsar "seguir". */
public enum FollowOutcome {
    /** Cuenta pública: ya le sigues. */
    FOLLOWING,
    /** Cuenta privada: se ha enviado una solicitud y tiene que aceptarla. */
    REQUESTED
}
