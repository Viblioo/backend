package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.output.post.PostCursor;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una página de las publicaciones de {@code userId} vista por {@code viewerId}.
 *
 * @param after
 *            nextCursor de la página anterior; null para la primera
 * @param limit
 *            publicaciones por página; null para el valor por defecto
 */
public record GetUserPostsQuery(UUID viewerId, UUID userId, @Nullable
PostCursor after, @Nullable
Integer limit) {
}
