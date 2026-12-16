package com.revibe.backend.application.ports.output.post;

import java.time.Instant;
import java.util.UUID;

/**
 * Posición en una lista ordenada por (createdAt, id): la feed (de la más reciente a la más antigua; lo nuevo sale
 * arriba, nunca detrás del cursor) o los comentarios de una publicación (del más antiguo al más reciente; lo nuevo sale
 * al final, siempre detrás del cursor). En los dos casos al paginar no se salta nada.
 */
public record PostCursor(Instant createdAt, UUID id) {
}
