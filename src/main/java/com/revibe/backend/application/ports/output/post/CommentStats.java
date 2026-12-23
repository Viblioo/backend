package com.revibe.backend.application.ports.output.post;

/**
 * Likes y respuestas de un comentario.
 *
 * @param likedByMe
 *            si quien mira le ha dado like
 * @param replyCount
 *            respuestas que puede ver quien mira
 */
public record CommentStats(long likeCount, boolean likedByMe, long replyCount) {

    public static final CommentStats NONE = new CommentStats(0, false, 0);
}
