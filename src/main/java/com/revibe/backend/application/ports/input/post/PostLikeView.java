package com.revibe.backend.application.ports.input.post;

/** Cómo queda el like después de darlo o quitarlo, para que la app pinte el número sin recargar la publicación. */
public record PostLikeView(long likeCount, boolean likedByMe) {
}
