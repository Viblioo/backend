package com.revibe.backend.application.ports.input.discovery;

import com.revibe.backend.application.ports.input.post.PostView;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param nextOffset
 *            null si no hay más
 */
public record ExplorePage(List<PostView> posts, @Nullable
Integer nextOffset) {
}
