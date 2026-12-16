package com.revibe.backend.application.ports.output.notification;

/** Qué ha pasado con el push de un móvil. */
public record PushResult(String pushToken, Status status) {

    public enum Status {
        SENT,
        /** El token ya no vale (app desinstalada...): hay que borrarlo. */
        INVALID_TOKEN,
        /** Otro error, puede que pasajero. */
        FAILED
    }

    // El token no sale en los logs
    @Override
    public String toString() {
        return "PushResult[" + status + "]";
    }
}
