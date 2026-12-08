package com.revibe.backend.application.ports.output.album;

import com.revibe.backend.application.ports.output.user.PublicUser;
import java.time.Instant;
import java.util.UUID;

/**
 * Una foto READY de la galería con quien la subió, tal como sale de la base de datos. Lleva keys, no URLs: el servicio
 * decide si entrega la foto real (solo con el álbum revelado).
 */
public record PhotoSummary(UUID id, PublicUser uploader, String storageKey, int width, int height, String blurHash,
        int likeCount, int commentCount, boolean likedByMe, Instant uploadedAt) {
}
