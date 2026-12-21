package com.revibe.backend.application.ports.input.event;

import java.util.UUID;

/** Ver un evento: cuál y quién lo pide (para aplicar la visibilidad). */
public record GetEventQuery(UUID eventId, UUID userId) {
}
