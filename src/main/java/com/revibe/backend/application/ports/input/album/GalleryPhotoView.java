package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.application.ports.input.user.UserCardView;
import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una foto tal como se pinta en la galería.
 *
 * @param url
 *            URL firmada de la foto real; null hasta que el álbum se revela (endsAt), también para quien la subió
 * @param mine
 *            la subió quien mira (para ofrecer borrarla)
 */
public record GalleryPhotoView(UUID id, UserCardView uploader, int width, int height, String blurHash, @Nullable
String url, int likeCount, int commentCount, boolean likedByMe, boolean mine, Instant uploadedAt) {

    @Override
    public String toString() {
        return "GalleryPhotoView[id=%s]".formatted(id);
    }
}
