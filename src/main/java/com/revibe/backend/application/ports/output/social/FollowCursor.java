package com.revibe.backend.application.ports.output.social;

import java.time.Instant;
import java.util.UUID;

/** Posición en una lista de seguidores/seguidos: la fecha del follow y el id de la otra persona (desempate). */
public record FollowCursor(Instant createdAt, UUID userId) {
}
