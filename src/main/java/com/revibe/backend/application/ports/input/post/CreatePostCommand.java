package com.revibe.backend.application.ports.input.post;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreatePostCommand(UUID userId, UUID eventId, String title, String placeName, BigDecimal lat,
        BigDecimal lon, List<UUID> photoIds, UUID coverPhotoId) {
}
