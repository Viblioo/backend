package com.revibe.backend.domain.exception;

/**
 * Ve el evento pero no es participante aceptado, así que no puede ver su contenido interno (participantes, gastos,
 * álbum). También cuando pide algo solo para organizadores, como las solicitudes.
 */
public class EventAccessDeniedException extends RuntimeException {

    public EventAccessDeniedException() {
        super("Solo los participantes del evento pueden ver esto");
    }
}
