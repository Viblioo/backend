package com.revibe.backend.application.ports.output.auth;

import java.util.Optional;
import java.util.UUID;

/**
 * Cambio de email pendiente de confirmar: un código de 6 cifras por usuario, con caducidad y pocos intentos. Pedir otro
 * sustituye al anterior.
 */
public interface EmailChangeCodePort {

    /** Guarda el cambio a {@code newEmail} y devuelve el código en claro. */
    String create(UUID userId, String newEmail);

    /**
     * Si el código es el bueno, devuelve el email nuevo y borra el cambio pendiente. Si no, cuenta el intento (al
     * quinto fallo el cambio pendiente se borra).
     */
    Optional<String> verify(UUID userId, String code);
}
