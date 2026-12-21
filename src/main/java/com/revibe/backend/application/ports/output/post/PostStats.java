package com.revibe.backend.application.ports.output.post;

/**
 * Likes y comentarios de una publicación.
 *
 * @param likedByMe
 *            si quien mira le ha dado like
 */
public record PostStats(long likeCount, long commentCount, boolean likedByMe) {

    public static final PostStats NONE = new PostStats(0, 0, false);
}
