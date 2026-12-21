package com.revibe.backend.application.ports.input.post;

import com.revibe.backend.application.ports.output.post.PostCursor;
import java.util.List;
import org.springframework.lang.Nullable;

/**
 * Una página de comentarios, del más antiguo al más reciente.
 *
 * @param nextCursor
 *            null si no hay más
 */
public record CommentPage(List<CommentView> comments, @Nullable
PostCursor nextCursor) {
}
