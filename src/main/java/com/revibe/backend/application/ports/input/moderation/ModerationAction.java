package com.revibe.backend.application.ports.input.moderation;

import java.util.Locale;

/** Qué hace el moderador con una denuncia. */
public enum ModerationAction {
    /** Borra lo denunciado (foto, publicación o comentario) y cierra todas las denuncias abiertas sobre ello. */
    DELETE_CONTENT,
    /** Ya se ha encargado por otra vía: no borra nada, pero cierra todas las denuncias abiertas sobre lo mismo. */
    MARK_ACTIONED,
    /** No hay nada que hacer: cierra solo esta. Las demás pueden ser por otro motivo. */
    DISMISS;

    public static ModerationAction fromKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
