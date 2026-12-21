package com.revibe.backend.application.service.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.post.CommentPage;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.application.ports.output.post.PostLikePort;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.CommentDeleteNotAllowedException;
import com.revibe.backend.domain.exception.CommentNotFoundException;
import com.revibe.backend.domain.model.Post;
import com.revibe.backend.domain.model.PostComment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PostCommentServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    private final UUID postAuthor = UUID.randomUUID();
    private final UUID commenter = UUID.randomUUID();
    private final UUID me = UUID.randomUUID();
    private final UUID photo = UUID.randomUUID();
    private final Post post = new Post(UUID.randomUUID(), postAuthor, UUID.randomUUID(), "Cena", "Madrid",
            BigDecimal.ONE, BigDecimal.ONE, List.of(photo), photo, NOW, NOW);

    @Mock
    private PostAccess access;
    @Mock
    private PostRepositoryPort postRepository;
    @Mock
    private PostCommentRepositoryPort commentRepository;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private AlbumRepositoryPort albumRepository;
    @Mock
    private PhotoRepositoryPort photoRepository;
    @Mock
    private FileStoragePort fileStorage;
    @Mock
    private PostLikePort postLikes;

    @Test
    void pagesInConversationOrderAndSaysWhatICanDelete() {
        PostComment mine = comment(me, NOW);
        PostComment theirs = comment(commenter, NOW.plusSeconds(1));
        PostComment extra = comment(commenter, NOW.plusSeconds(2));
        when(access.requireVisible(post.getId(), me)).thenReturn(post);
        when(commentRepository.findPage(post.getId(), me, null, 3)).thenReturn(List.of(mine, theirs, extra));
        givenActive(me, commenter);

        CommentPage page = service().list(post.getId(), me, null, 2);

        assertThat(page.comments()).extracting("id").containsExactly(mine.getId(), theirs.getId());
        assertThat(page.comments()).extracting("canDelete").containsExactly(true, false);
        assertThat(page.nextCursor()).isEqualTo(new PostCursor(theirs.getCreatedAt(), theirs.getId()));
    }

    @Test
    void thePostAuthorCanDeleteAnyComment() {
        PostComment comment = comment(commenter, NOW);
        when(commentRepository.findById(comment.getId())).thenReturn(Optional.of(comment));
        when(postRepository.findById(post.getId())).thenReturn(Optional.of(post));

        service().delete(post.getId(), comment.getId(), postAuthor);

        verify(commentRepository).delete(comment.getId());
    }

    @Test
    void othersCannotDeleteIt() {
        PostComment comment = comment(commenter, NOW);
        when(commentRepository.findById(comment.getId())).thenReturn(Optional.of(comment));
        when(postRepository.findById(post.getId())).thenReturn(Optional.of(post));

        assertThatThrownBy(() -> service().delete(post.getId(), comment.getId(), me))
                .isInstanceOf(CommentDeleteNotAllowedException.class);
        verify(commentRepository, never()).delete(any());
    }

    @Test
    void aCommentOfAnotherPostIsNotFound() {
        PostComment comment = comment(commenter, NOW);
        when(commentRepository.findById(comment.getId())).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> service().delete(UUID.randomUUID(), comment.getId(), commenter))
                .isInstanceOf(CommentNotFoundException.class);
    }

    private PostCommentService service() {
        return new PostCommentService(access, postRepository, commentRepository, userQuery,
                new PostPhotos(albumRepository, photoRepository, userQuery, fileStorage, postLikes), 20, 50);
    }

    private void givenActive(UUID... userIds) {
        when(userQuery.findActiveByIds(anyCollection())).thenAnswer(inv -> List.of(userIds)
                .stream()
                .filter(id -> inv.<Collection<UUID>>getArgument(0).contains(id))
                .map(id -> new PublicUser(id, "u" + id, "Test", null, null, null, false))
                .toList());
    }

    private PostComment comment(UUID author, Instant createdAt) {
        return new PostComment(UUID.randomUUID(), post.getId(), author, "Hola", createdAt);
    }
}
