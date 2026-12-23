package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.output.post.PostCursor;
import java.util.List;
import org.springframework.lang.Nullable;

/**
 * Una página de publicaciones (la feed o las de un usuario).
 *
 * @param nextCursor
 *            null si no hay más
 */
public record FeedPage(List<PostView> posts, @Nullable
PostCursor nextCursor) {
}
