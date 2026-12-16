package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.post.PostLikeView;
import io.swagger.v3.oas.annotations.media.Schema;

/** Cómo queda el like después de darlo o quitarlo. */
public record PostLikeResponse(
        long likeCount,
        @Schema(description = "Si le has dado like")
        boolean likedByMe) {

    public static PostLikeResponse from(PostLikeView view) {
        return new PostLikeResponse(view.likeCount(), view.likedByMe());
    }
}
