package com.revibe.backend.application.ports.output.discovery;

import java.util.List;
import java.util.UUID;

/**
 * Alguien a quien quizá conozca quien mira, según el grafo. Hay que confirmarlo en PostgreSQL antes de enseñarlo.
 *
 * @param mutualIds
 *            a quién sigue quien mira que también sigue a esta persona
 * @param sharedPlanIds
 *            planes ya empezados en los que han estado los dos
 */
public record UserCandidate(UUID userId, boolean followsViewer, List<UUID> mutualIds, List<UUID> sharedPlanIds) {
}
