package com.revibe.backend.application.ports.output.album;

import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.domain.model.MediaType;
import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una foto o un vídeo READY de la galería con quien lo subió, tal como sale de la base de datos. Lleva keys, no URLs:
 * el servicio decide si entrega el fichero real (solo con el álbum revelado).
 *
 * @param durationMs
 *            solo vídeos
 * @param posterKey
 *            solo vídeos: su portada
 */
public record PhotoSummary(UUID id, PublicUser uploader, String storageKey, int width, int height, String blurHash,
        int likeCount, int commentCount, boolean likedByMe, Instant uploadedAt, MediaType mediaType, @Nullable
        Integer durationMs, @Nullable
        String posterKey) {
}
