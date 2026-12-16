package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.CommentPage;
import com.revibe.backend.infrastructure.adapters.input.rest.PostCursorCodec;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Una página de comentarios. */
public record CommentPageResponse(
        @Schema(description = "Del más antiguo al más reciente")
        List<CommentResponse> comments,
        @Schema(description = "Para la página siguiente (?cursor=...). null si no hay más")
        String nextCursor) {

    public static CommentPageResponse from(CommentPage page) {
        return new CommentPageResponse(page.comments().stream().map(CommentResponse::from).toList(),
                PostCursorCodec.encode(page.nextCursor()));
    }
}
