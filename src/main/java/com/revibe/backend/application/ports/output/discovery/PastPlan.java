package com.revibe.backend.application.ports.output.discovery;

import java.time.Instant;
import java.util.UUID;

/** Un plan ya empezado en el que estuvo quien mira. */
public record PastPlan(UUID id, String title, Instant startsAt) {
}
