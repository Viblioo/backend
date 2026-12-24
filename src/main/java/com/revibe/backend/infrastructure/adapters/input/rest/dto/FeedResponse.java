package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.FeedPage;
import com.revibe.backend.infrastructure.adapters.input.rest.PostCursorCodec;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Una página de publicaciones (la feed o las de un usuario). */
public record FeedResponse(
        @Schema(description = "De la más reciente a la más antigua")
        List<PostResponse> posts,
        @Schema(description = "Para la página siguiente (?cursor=...). null si no hay más")
        String nextCursor) {

    public static FeedResponse from(FeedPage page) {
        return new FeedResponse(page.posts().stream().map(PostResponse::from).toList(),
                PostCursorCodec.encode(page.nextCursor()));
    }
}
