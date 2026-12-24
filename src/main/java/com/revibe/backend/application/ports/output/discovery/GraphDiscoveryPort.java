package com.revibe.backend.application.ports.output.discovery;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Lecturas del grafo social. Va con algo de retraso respecto a PostgreSQL: solo propone. */
public interface GraphDiscoveryPort {

    /**
     * Gente a la que {@code viewerId} no sigue y con la que tiene algo en común, primero con quien más.
     *
     * @throws com.revibe.backend.application.ports.output.outbox.GraphUnavailableException
     *             si el grafo no responde
     */
    List<UserCandidate> findUserCandidates(UUID viewerId, Instant now, int limit);
}
