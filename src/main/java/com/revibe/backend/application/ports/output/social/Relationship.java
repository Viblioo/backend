package com.revibe.backend.application.ports.output.social;

/**
 * Relación de un usuario (viewer) con otro, vista desde el viewer.
 *
 * @param following
 *            el viewer le sigue
 * @param followedBy
 *            él sigue al viewer
 * @param requestSent
 *            el viewer le ha enviado una solicitud que sigue pendiente
 * @param requestReceived
 *            él ha enviado al viewer una solicitud que sigue pendiente
 * @param blocking
 *            el viewer le ha bloqueado
 * @param blockedBy
 *            él ha bloqueado al viewer. No se enseña nunca: con esto el otro "no existe" (404)
 */
public record Relationship(boolean following, boolean followedBy, boolean requestSent, boolean requestReceived,
        boolean blocking, boolean blockedBy) {

    /** Se siguen mutuamente. */
    public boolean friends() {
        return following && followedBy;
    }
}
