package com.revibe.backend.application.service.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.post.FeedPage;
import com.revibe.backend.application.ports.input.post.GetFeedQuery;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.application.ports.output.post.PostLikePort;
import com.revibe.backend.application.ports.output.post.PostQueryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.model.MediaType;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import com.revibe.backend.domain.model.Post;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetFeedServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    private final UUID me = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();

    @Mock
    private PostQueryPort postQuery;
    @Mock
    private AlbumRepositoryPort albumRepository;
    @Mock
    private PhotoRepositoryPort photoRepository;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private FileStoragePort fileStorage;
    @Mock
    private PostLikePort postLikes;

    @Test
    void readsOneMoreToKnowIfThereIsAnotherPage() {
        Photo a = photo(PhotoStatus.READY);
        Photo b = photo(PhotoStatus.READY);
        Post newer = post(friend, NOW, a);
        Post older = post(me, NOW.minusSeconds(60), b);
        Post oldest = post(me, NOW.minusSeconds(120), b);
        when(postQuery.findFeed(me, null, 3)).thenReturn(List.of(newer, older, oldest));
        givenPhotos(a, b);
        givenActive(me, friend);

        FeedPage page = service().get(new GetFeedQuery(me, null, 2));

        assertThat(page.posts()).extracting("id").containsExactly(newer.getId(), older.getId());
        assertThat(page.posts().getFirst().author().user().id()).isEqualTo(friend);
        assertThat(page.posts().getFirst().cover().id()).isEqualTo(a.getId());
        assertThat(page.nextCursor()).isEqualTo(new PostCursor(older.getCreatedAt(), older.getId()));
    }

    @Test
    void lastPageHasNoCursor() {
        Photo a = photo(PhotoStatus.READY);
        PostCursor after = new PostCursor(NOW, UUID.randomUUID());
        Post post = post(me, NOW.minusSeconds(60), a);
        when(postQuery.findFeed(me, after, 21)).thenReturn(List.of(post));
        givenPhotos(a);
        givenActive(me);

        FeedPage page = service().get(new GetFeedQuery(me, after, null));

        assertThat(page.posts()).hasSize(1);
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void skipsPostsWhoseAuthorIsNoLongerActiveButKeepsTheCursor() {
        Photo a = photo(PhotoStatus.READY);
        Post gone = post(friend, NOW, a);
        Post mine = post(me, NOW.minusSeconds(60), a);
        when(postQuery.findFeed(me, null, 2)).thenReturn(List.of(mine, gone));
        givenPhotos(a);
        givenActive(me);

        FeedPage page = service().get(new GetFeedQuery(me, null, 1));

        assertThat(page.posts()).extracting("id").containsExactly(mine.getId());
        assertThat(page.nextCursor()).isEqualTo(new PostCursor(mine.getCreatedAt(), mine.getId()));
    }

    @Test
    void limitIsCappedAtTheMax() {
        when(postQuery.findFeed(any(), isNull(), eq(51))).thenReturn(List.of());

        FeedPage page = service().get(new GetFeedQuery(me, null, 500));

        assertThat(page.posts()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    private GetFeedService service() {
        PostPhotos postPhotos = new PostPhotos(albumRepository, photoRepository, userQuery, fileStorage, postLikes);
        return new GetFeedService(postQuery, new PostPages(postPhotos, 20, 50));
    }

    private void givenPhotos(Photo... photos) {
        when(photoRepository.findAllByIds(anyCollection())).thenAnswer(inv -> List.of(photos)
                .stream()
                .filter(p -> inv.<Collection<UUID>>getArgument(0).contains(p.getId()))
                .toList());
        when(fileStorage.getUrl(any()))
                .thenAnswer(inv -> inv.getArgument(0) == null ? null : "https://cdn/" + inv.getArgument(0));
    }

    private void givenActive(UUID... userIds) {
        when(userQuery.findActiveByIds(anyCollection())).thenAnswer(inv -> List.of(userIds)
                .stream()
                .filter(id -> inv.<Collection<UUID>>getArgument(0).contains(id))
                .map(id -> new PublicUser(id, "u" + id, "Test", null, null, null, false))
                .toList());
    }

    private static Post post(UUID author, Instant createdAt, Photo cover) {
        return new Post(UUID.randomUUID(), author, UUID.randomUUID(), "Cena", null, "Madrid",
                new BigDecimal("40.416775"), new BigDecimal("-3.703790"), List.of(cover.getId()), cover.getId(),
                createdAt, createdAt);
    }

    private static Photo photo(PhotoStatus status) {
        UUID id = UUID.randomUUID();
        return new Photo(id, UUID.randomUUID(), UUID.randomUUID(), "events/e/photos/" + id + ".jpg", "image/jpeg",
                1000, 100, 80, "LEHV6nWB2yk8pyo0adR*.7kCMdnj", status, 0, 0, NOW, NOW, MediaType.PHOTO, null, null,
                null);
    }
}
