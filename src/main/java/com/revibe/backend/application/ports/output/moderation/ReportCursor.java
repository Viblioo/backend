package com.revibe.backend.application.ports.output.moderation;

import java.time.Instant;
import java.util.UUID;

/** Posición en la lista de denuncias: la fecha de la denuncia y su id (desempate). */
public record ReportCursor(Instant createdAt, UUID id) {
}
