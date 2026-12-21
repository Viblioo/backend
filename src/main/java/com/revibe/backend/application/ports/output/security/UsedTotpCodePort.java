package com.revibe.backend.application.ports.output.security;

import java.util.UUID;

/** Recuerda qué códigos TOTP ya se han usado, para que uno visto (o interceptado) no sirva otra vez. */
public interface UsedTotpCodePort {

    /** Marca como usado el código del intervalo {@code timeStep}. Devuelve false si ya estaba usado. */
    boolean markUsed(UUID userId, long timeStep);
}
