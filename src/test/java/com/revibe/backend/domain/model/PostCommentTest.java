package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.CommentDeleteNotAllowedException;
import com.revibe.backend.domain.exception.InvalidPostDataException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PostCommentTest {

    private final UUID postId = UUID.randomUUID();
    private final UUID commenter = UUID.randomUUID();
    private final UUID postAuthor = UUID.randomUUID();

    @Test
    void stripsTheBody() {
        assertThat(PostComment.create(postId, commenter, "  ¡Qué noche!  ").getBody()).isEqualTo("¡Qué noche!");
    }

    @Test
    void rejectsBlankOrTooLongBodies() {
        assertThatThrownBy(() -> PostComment.create(postId, commenter, "   "))
                .isInstanceOf(InvalidPostDataException.class)
                .extracting("field")
                .isEqualTo("body");
        assertThatThrownBy(() -> PostComment.create(postId, commenter, "x".repeat(PostComment.MAX_BODY_LENGTH + 1)))
                .extracting("field")
                .isEqualTo("body");
    }

    @Test
    void repliesHangFromTheCommentThatOpensTheThread() {
        PostComment root = new PostComment(UUID.randomUUID(), postId, commenter, null, "Hola", Instant.now());
        PostComment reply = root.reply(postAuthor, " ¿Qué tal? ");
        PostComment savedReply = new PostComment(UUID.randomUUID(), postId, postAuthor, reply.getParentId(), "x",
                Instant.now());

        assertThat(root.isReply()).isFalse();
        assertThat(reply.getParentId()).isEqualTo(root.getId());
        assertThat(reply.getPostId()).isEqualTo(postId);
        assertThat(reply.getAuthorId()).isEqualTo(postAuthor);
        assertThat(reply.getBody()).isEqualTo("¿Qué tal?");
        assertThat(savedReply.reply(commenter, "Bien").getParentId()).isEqualTo(root.getId());
        assertThatThrownBy(() -> root.reply(postAuthor, " ")).isInstanceOf(InvalidPostDataException.class);
    }

    @Test
    void itsAuthorOrThePostAuthorCanDeleteIt() {
        PostComment comment = PostComment.create(postId, commenter, "Hola");

        comment.checkCanDelete(commenter, postAuthor);
        comment.checkCanDelete(postAuthor, postAuthor);
        assertThatThrownBy(() -> comment.checkCanDelete(UUID.randomUUID(), postAuthor))
                .isInstanceOf(CommentDeleteNotAllowedException.class);
    }
}
