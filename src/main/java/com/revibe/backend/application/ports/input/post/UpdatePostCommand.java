package com.revibe.backend.application.ports.input.post;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Lo que viene a null no cambia; una descripción vacía la quita. {@code photoIds} sustituye la lista entera (y su
 * orden).
 */
public record UpdatePostCommand(UUID postId, UUID userId, String title, @Nullable
String description, String placeName, BigDecimal lat,
        BigDecimal lon, List<UUID> photoIds, UUID coverPhotoId) {
}
