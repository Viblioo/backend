package com.revibe.backend.domain.model;

import java.util.Locale;

/** Motivo de una denuncia (report.reason). En minúsculas en la BD y en la API. */
public enum ReportReason {
    SPAM, HARASSMENT, NUDITY, VIOLENCE, HATE, SELF_HARM, IMPERSONATION, OTHER;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ReportReason fromKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
