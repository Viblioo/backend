package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.input.user.UserCardView;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una publicación tal como la ve un usuario concreto.
 *
 * @param description
 *            null si no tiene
 * @param cover
 *            la portada; también está en {@code photos}
 * @param photos
 *            en el orden que eligió el autor, solo las que siguen en el álbum
 * @param likedByMe
 *            si quien mira le ha dado like
 */
public record PostView(UUID id, UserCardView author, UUID eventId, String title, @Nullable
String description, String placeName, BigDecimal lat,
        BigDecimal lon, PostPhotoView cover, List<PostPhotoView> photos, long likeCount, long commentCount,
        boolean likedByMe, Instant createdAt, Instant updatedAt) {

    @Override
    public String toString() {
        return "PostView[id=%s]".formatted(id);
    }
}
