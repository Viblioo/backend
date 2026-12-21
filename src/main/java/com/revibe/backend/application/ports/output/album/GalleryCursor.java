package com.revibe.backend.application.ports.output.album;

import java.time.Instant;
import java.util.UUID;

/**
 * Posición en la galería, que va de la más reciente a la más antigua por (uploadedAt, id). Una foto confirmada después
 * aparece arriba, nunca detrás del cursor, así que al paginar no se salta ninguna.
 */
public record GalleryCursor(Instant uploadedAt, UUID id) {
}
