package com.revibe.backend.application.ports.input.post;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Lo que viene a null no cambia. {@code photoIds} sustituye la lista entera (y su orden). */
public record UpdatePostCommand(UUID postId, UUID userId, String title, String placeName, BigDecimal lat,
        BigDecimal lon, List<UUID> photoIds, UUID coverPhotoId) {
}
