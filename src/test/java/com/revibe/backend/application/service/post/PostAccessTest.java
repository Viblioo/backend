package com.revibe.backend.application.service.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.PostNotFoundException;
import com.revibe.backend.domain.model.Post;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PostAccessTest {

    private final UUID author = UUID.randomUUID();
    private final UUID viewer = UUID.randomUUID();
    private final UUID photo = UUID.randomUUID();
    private final Post post = new Post(UUID.randomUUID(), author, UUID.randomUUID(), "Cena", null, "Madrid",
            BigDecimal.ONE, BigDecimal.ONE, List.of(photo), photo, Instant.EPOCH, Instant.EPOCH);

    @Mock
    private PostRepositoryPort postRepository;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private FollowRepositoryPort followRepository;

    private PostAccess access;

    @BeforeEach
    void setUp() {
        access = new PostAccess(postRepository, userQuery, socialGraph, followRepository);
        when(postRepository.findById(post.getId())).thenReturn(Optional.of(post));
    }

    @Test
    void theAuthorAlwaysSeesIt() {
        assertThat(access.requireVisible(post.getId(), author)).isSameAs(post);
    }

    @Test
    void publicAccountsAreSeenByAnyoneNotBlocked() {
        givenAuthor(false);

        assertThat(access.requireVisible(post.getId(), viewer)).isSameAs(post);
    }

    @Test
    void privateAccountsOnlyByFollowers() {
        givenAuthor(true);

        assertThatThrownBy(() -> access.requireVisible(post.getId(), viewer))
                .isInstanceOf(PostNotFoundException.class);

        when(followRepository.exists(viewer, author)).thenReturn(true);
        assertThat(access.requireVisible(post.getId(), viewer)).isSameAs(post);
    }

    @Test
    void aBlockHidesIt() {
        givenAuthor(false);
        when(socialGraph.isBlockedEitherWay(viewer, author)).thenReturn(true);

        assertThatThrownBy(() -> access.requireVisible(post.getId(), viewer))
                .isInstanceOf(PostNotFoundException.class);
    }

    @Test
    void inactiveAuthorsAreHidden() {
        when(userQuery.findActive(author)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> access.requireVisible(post.getId(), viewer))
                .isInstanceOf(PostNotFoundException.class);
    }

    private void givenAuthor(boolean isPrivate) {
        when(userQuery.findActive(author))
                .thenReturn(Optional.of(new PublicUser(author, "ana", "Ana", null, null, null, isPrivate)));
        lenient().when(socialGraph.isBlockedEitherWay(viewer, author)).thenReturn(false);
    }
}
