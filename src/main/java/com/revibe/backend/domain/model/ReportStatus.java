package com.revibe.backend.domain.model;

import java.util.Locale;

/** Cómo está una denuncia (report.status). En minúsculas en la BD y en la API. */
public enum ReportStatus {
    OPEN,
    /** Un moderador ha hecho algo: borrar el contenido o encargarse por otra vía. */
    ACTIONED,
    /** Un moderador la ha revisado y no había nada que hacer. */
    DISMISSED;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ReportStatus fromKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
