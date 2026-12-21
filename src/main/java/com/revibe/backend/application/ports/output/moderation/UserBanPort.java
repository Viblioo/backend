package com.revibe.backend.application.ports.output.moderation;

import java.time.Instant;
import java.util.UUID;

/** Banear cuentas: pasan a SUSPENDED, con quién, cuándo y por qué. */
public interface UserBanPort {

    /**
     * Banea a {@code userId} con el motivo de esa denuncia y borra sus móviles, para que no le lleguen más push. false
     * si no había nada que hacer: es moderador o su cuenta no está activa (ya baneada, borrada...).
     */
    boolean ban(UUID userId, UUID moderatorId, UUID reportId, Instant now);

    /** Vuelve a activar la cuenta. false si no estaba baneada. */
    boolean unban(UUID userId);
}
