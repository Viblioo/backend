package com.revibe.backend.application.service.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.post.FeedPage;
import com.revibe.backend.application.ports.input.post.GetUserPostsQuery;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.application.ports.output.post.PostQueryPort;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.PrivateProfileException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.Post;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetUserPostsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T12:00:00Z");

    private final UUID author = UUID.randomUUID();
    private final UUID viewer = UUID.randomUUID();

    @Mock
    private PostRepositoryPort postRepository;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private FollowRepositoryPort followRepository;
    @Mock
    private PostQueryPort postQuery;
    @Mock
    private PostPhotos postPhotos;

    @Test
    void publicAccountsAreSeenByAnyoneAndPaged() {
        givenAuthor(false);
        PostCursor after = new PostCursor(NOW, UUID.randomUUID());
        Post newer = post(NOW.minusSeconds(60));
        Post older = post(NOW.minusSeconds(120));
        when(postQuery.findByAuthor(author, after, 2)).thenReturn(List.of(newer, older));
        when(postPhotos.toViews(List.of(newer), viewer)).thenReturn(List.of());

        FeedPage page = service().get(new GetUserPostsQuery(viewer, author, after, 1));

        assertThat(page.nextCursor()).isEqualTo(new PostCursor(newer.getCreatedAt(), newer.getId()));
    }

    @Test
    void privateAccountsOnlyByFollowers() {
        givenAuthor(true);
        assertThatThrownBy(() -> get(viewer)).isInstanceOf(PrivateProfileException.class);
        verifyNoInteractions(postQuery);

        when(followRepository.exists(viewer, author)).thenReturn(true);
        givenNoPosts();
        assertThat(get(viewer).nextCursor()).isNull();
    }

    @Test
    void youAlwaysSeeYourOwnEvenIfPrivate() {
        givenAuthor(true);
        givenNoPosts();

        assertThat(get(author).posts()).isEmpty();
        verifyNoInteractions(socialGraph, followRepository);
    }

    @Test
    void aBlockLooksLikeTheUserDoesNotExist() {
        givenAuthor(false);
        when(socialGraph.isBlockedEitherWay(viewer, author)).thenReturn(true);

        assertThatThrownBy(() -> get(viewer)).isInstanceOf(UserNotFoundException.class);
        verifyNoInteractions(postQuery);
    }

    @Test
    void unknownOrInactiveUsersAreNotFound() {
        when(userQuery.findActive(author)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> get(viewer)).isInstanceOf(UserNotFoundException.class);
        verifyNoInteractions(postQuery);
    }

    private FeedPage get(UUID as) {
        return service().get(new GetUserPostsQuery(as, author, null, null));
    }

    private GetUserPostsService service() {
        return new GetUserPostsService(new PostAccess(postRepository, userQuery, socialGraph, followRepository),
                postQuery, new PostPages(postPhotos, 20, 50));
    }

    private void givenNoPosts() {
        when(postQuery.findByAuthor(eq(author), any(), anyInt())).thenReturn(List.of());
        when(postPhotos.toViews(anyList(), any())).thenReturn(List.of());
    }

    private void givenAuthor(boolean isPrivate) {
        when(userQuery.findActive(author))
                .thenReturn(Optional.of(new PublicUser(author, "ana", "Ana", null, null, null, isPrivate)));
        lenient().when(socialGraph.isBlockedEitherWay(viewer, author)).thenReturn(false);
    }

    private Post post(Instant createdAt) {
        UUID photo = UUID.randomUUID();
        return new Post(UUID.randomUUID(), author, UUID.randomUUID(), "Cena", null, "Madrid", BigDecimal.ONE,
                BigDecimal.ONE, List.of(photo), photo, createdAt, createdAt);
    }
}
