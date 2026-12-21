package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.EventVisibility;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record UpdateEventCommand(
        UUID eventId,
        UUID userId,
        String title,
        String description,
        String placeName,
        BigDecimal lat,
        BigDecimal lon,
        Instant startsAt,
        Instant endsAt,
        EventVisibility visibility,
        Integer maxParticipants,
        String currency,
        String coverKey,
        Short categoryId) {
}
