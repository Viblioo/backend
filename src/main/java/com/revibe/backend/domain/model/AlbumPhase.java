package com.revibe.backend.domain.model;

import java.time.Instant;

/**
 * En qué momento está el álbum secreto de un evento. Sale de las horas del evento, no se guarda: si el organizador
 * cambia startsAt o endsAt, el álbum se mueve con ellas.
 */
public enum AlbumPhase {

    /** Antes de startsAt: no se sube nada y la galería está vacía. */
    NOT_STARTED,

    /** Entre startsAt y endsAt: se suben fotos y la galería las enseña todas, pero borrosas. */
    OPEN,

    /** Desde endsAt: no se suben más y todas se ven nítidas. */
    REVEALED;

    /** Solo revelado se entregan las fotos reales. Antes, nadie (ni quien la subió) recibe más que el blurHash. */
    public boolean showsOriginals() {
        return this == REVEALED;
    }

    public static AlbumPhase at(Instant startsAt, Instant endsAt, Instant now) {
        if (now.isBefore(startsAt)) {
            return NOT_STARTED;
        }
        return now.isBefore(endsAt) ? OPEN : REVEALED;
    }

    public static AlbumPhase of(Event event, Instant now) {
        return at(event.getStartsAt(), event.getEndsAt(), now);
    }
}
