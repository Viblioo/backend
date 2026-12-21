package com.revibe.backend.application.ports.input.moderation;

import java.time.Instant;
import java.util.UUID;

/**
 * @param created
 *            false si ya había una denuncia abierta de esa persona sobre lo mismo: se devuelve esa, sin cambiarla
 */
public record ReportResult(UUID id, Instant createdAt, boolean created) {
}
