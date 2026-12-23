package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.domain.model.MediaType;
import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una foto o un vídeo tal como se pinta en la galería.
 *
 * @param url
 *            URL firmada de la foto o el vídeo real; null hasta que el álbum se revela (endsAt), también para quien lo
 *            subió
 * @param mine
 *            la subió quien mira (para ofrecer borrarla)
 * @param durationMs
 *            solo vídeos; se da también antes de revelar, para pintar "0:12" sobre el borroso
 * @param posterUrl
 *            solo vídeos: URL firmada de la portada; null hasta que el álbum se revela, igual que url
 */
public record GalleryPhotoView(UUID id, UserCardView uploader, int width, int height, String blurHash, @Nullable
String url, int likeCount, int commentCount, boolean likedByMe, boolean mine, Instant uploadedAt,
        MediaType mediaType, @Nullable
        Integer durationMs, @Nullable
        String posterUrl) {

    @Override
    public String toString() {
        return "GalleryPhotoView[id=%s]".formatted(id);
    }
}
