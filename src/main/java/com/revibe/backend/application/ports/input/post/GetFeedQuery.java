package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.output.post.PostCursor;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * @param after
 *            nextCursor de la página anterior; null para la primera
 * @param limit
 *            publicaciones por página; null para el valor por defecto
 */
public record GetFeedQuery(UUID userId, @Nullable
PostCursor after, @Nullable
Integer limit) {
}
