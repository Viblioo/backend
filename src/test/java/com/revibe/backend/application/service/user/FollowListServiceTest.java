package com.revibe.backend.application.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.user.FollowListQuery;
import com.revibe.backend.application.ports.output.social.FollowCursor;
import com.revibe.backend.application.ports.output.social.FollowEntry;
import com.revibe.backend.application.ports.output.social.FollowQueryPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.SocialGraphPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.PrivateProfileException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FollowListServiceTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @Mock
    private UserQueryPort userQuery;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private FollowRepositoryPort followRepository;
    @Mock
    private FollowQueryPort followQuery;
    @Mock
    private FileStoragePort fileStorage;

    @InjectMocks
    private FollowListService service;

    private static PublicUser user(UUID id, boolean isPrivate) {
        return new PublicUser(id, "u" + id.toString().substring(0, 6), "Nombre", null, null, null, isPrivate);
    }

    private static FollowEntry entry(int i) {
        return new FollowEntry(user(UUID.randomUUID(), false), Instant.parse("2026-12-01T00:00:00Z").minusSeconds(i),
                i % 2 == 0);
    }

    @Test
    void paginatesWithCursor() {
        when(userQuery.findActive(OTHER)).thenReturn(Optional.of(user(OTHER, false)));
        List<FollowEntry> rows = IntStream.range(0, 3).mapToObj(FollowListServiceTest::entry).toList();
        when(followQuery.findFollowers(eq(OTHER), eq(ME), any(), eq(3))).thenReturn(rows);

        var page = service.followers(new FollowListQuery(ME, OTHER, null, 2));

        assertThat(page.items()).hasSize(2);
        assertThat(page.items().get(0).followedByViewer()).isTrue();
        assertThat(page.next()).isEqualTo(new FollowCursor(rows.get(1).since(), rows.get(1).user().id()));
    }

    @Test
    void lastPageHasNoCursor() {
        when(userQuery.findActive(OTHER)).thenReturn(Optional.of(user(OTHER, false)));
        when(followQuery.findFollowing(eq(OTHER), eq(ME), any(), anyInt())).thenReturn(List.of(entry(0)));

        assertThat(service.following(new FollowListQuery(ME, OTHER, null, null)).next()).isNull();
    }

    @Test
    void privateAccountNeedsFollow() {
        when(userQuery.findActive(OTHER)).thenReturn(Optional.of(user(OTHER, true)));
        when(followRepository.exists(ME, OTHER)).thenReturn(false);

        assertThatThrownBy(() -> service.followers(new FollowListQuery(ME, OTHER, null, null)))
                .isInstanceOf(PrivateProfileException.class);
    }

    @Test
    void privateAccountIsVisibleToItsFollowersAndItself() {
        when(userQuery.findActive(OTHER)).thenReturn(Optional.of(user(OTHER, true)));
        when(followRepository.exists(ME, OTHER)).thenReturn(true);
        when(followQuery.findFollowers(eq(OTHER), eq(ME), any(), anyInt())).thenReturn(List.of());
        assertThat(service.followers(new FollowListQuery(ME, OTHER, null, null)).items()).isEmpty();

        when(userQuery.findActive(ME)).thenReturn(Optional.of(user(ME, true)));
        when(followQuery.findFollowers(eq(ME), eq(ME), any(), anyInt())).thenReturn(List.of());
        assertThat(service.followers(new FollowListQuery(ME, ME, null, null)).items()).isEmpty();
    }

    @Test
    void blockedIsNotFound() {
        when(userQuery.findActive(OTHER)).thenReturn(Optional.of(user(OTHER, false)));
        when(socialGraph.isBlockedEitherWay(ME, OTHER)).thenReturn(true);

        assertThatThrownBy(() -> service.followers(new FollowListQuery(ME, OTHER, null, null)))
                .isInstanceOf(UserNotFoundException.class);
    }
}
