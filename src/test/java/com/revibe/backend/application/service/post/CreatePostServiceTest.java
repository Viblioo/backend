package com.revibe.backend.application.service.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.post.CreatePostCommand;
import com.revibe.backend.application.ports.input.post.PostView;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostLikePort;
import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.AlbumNotRevealedException;
import com.revibe.backend.domain.exception.InvalidPostDataException;
import com.revibe.backend.domain.model.Album;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.MediaType;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import com.revibe.backend.domain.model.Post;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreatePostServiceTest {

    private static final Instant STARTS = Instant.parse("2026-12-12T20:00:00Z");
    private static final Instant ENDS = Instant.parse("2026-12-13T02:00:00Z");
    private static final BigDecimal LAT = new BigDecimal("40.416775");
    private static final BigDecimal LON = new BigDecimal("-3.703790");

    private final UUID me = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final UUID albumId = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private AlbumRepositoryPort albumRepository;
    @Mock
    private PhotoRepositoryPort photoRepository;
    @Mock
    private UserQueryPort userQuery;
    @Mock
    private FileStoragePort fileStorage;
    @Mock
    private PostRepositoryPort postRepository;
    @Mock
    private PostLikePort postLikes;

    private Clock clock = Clock.fixed(ENDS.plusSeconds(60), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        when(access.requireAcceptedMember(eventId, me)).thenReturn(member());
    }

    @Test
    void publishesPhotosOfTheRevealedAlbum() {
        Photo first = photo(albumId, PhotoStatus.READY);
        Photo second = photo(albumId, PhotoStatus.READY);
        givenAlbumWith(first, second);
        when(userQuery.findActive(me))
                .thenReturn(Optional.of(new PublicUser(me, "ana", "Ana", null, null, null, false)));
        when(fileStorage.getUrl(any()))
                .thenAnswer(inv -> inv.getArgument(0) == null ? null : "https://cdn/" + inv.getArgument(0));
        when(postRepository.save(any())).thenAnswer(inv -> saved(inv.getArgument(0)));

        PostView view = service().create(command(List.of(second.getId(), first.getId()), first.getId()));

        assertThat(view.photos()).extracting("id").containsExactly(second.getId(), first.getId());
        assertThat(view.cover().id()).isEqualTo(first.getId());
        assertThat(view.cover().url()).isEqualTo("https://cdn/" + first.getStorageKey());
        assertThat(view.author().user().id()).isEqualTo(me);
        assertThat(view.cover().mediaType()).isEqualTo(MediaType.PHOTO);
        assertThat(view.cover().posterUrl()).isNull();
    }

    @Test
    void videosArePublishedWithTheirPosterAndDuration() {
        Photo photo = photo(albumId, PhotoStatus.READY);
        Photo video = video(albumId);
        givenAlbumWith(photo, video);
        when(userQuery.findActive(me))
                .thenReturn(Optional.of(new PublicUser(me, "ana", "Ana", null, null, null, false)));
        when(fileStorage.getUrl(any()))
                .thenAnswer(inv -> inv.getArgument(0) == null ? null : "https://cdn/" + inv.getArgument(0));
        when(postRepository.save(any())).thenAnswer(inv -> saved(inv.getArgument(0)));

        PostView view = service().create(command(List.of(video.getId(), photo.getId()), video.getId()));

        assertThat(view.cover().id()).isEqualTo(video.getId());
        assertThat(view.cover().mediaType()).isEqualTo(MediaType.VIDEO);
        assertThat(view.cover().url()).isEqualTo("https://cdn/" + video.getStorageKey());
        assertThat(view.cover().posterUrl()).isEqualTo("https://cdn/" + video.getPosterKey());
        assertThat(view.cover().durationMs()).isEqualTo(12_000);
        assertThat(view.photos()).extracting("mediaType").containsExactly(MediaType.VIDEO, MediaType.PHOTO);
    }

    @Test
    void cannotPublishBeforeTheAlbumIsRevealed() {
        clock = Clock.fixed(ENDS.minusSeconds(60), ZoneOffset.UTC);
        UUID photoId = UUID.randomUUID();

        assertThatThrownBy(() -> service().create(command(List.of(photoId), photoId)))
                .isInstanceOf(AlbumNotRevealedException.class);
        verify(postRepository, never()).save(any());
    }

    @Test
    void cannotMixPhotosFromAnotherEvent() {
        Photo mine = photo(albumId, PhotoStatus.READY);
        Photo other = photo(UUID.randomUUID(), PhotoStatus.READY);
        givenAlbumWith(mine, other);

        assertThatThrownBy(() -> service().create(command(List.of(mine.getId(), other.getId()), mine.getId())))
                .isInstanceOf(InvalidPostDataException.class)
                .extracting("field")
                .isEqualTo("photoIds");
        verify(postRepository, never()).save(any());
    }

    @Test
    void cannotPublishDeletedOrMissingPhotos() {
        Photo deleted = photo(albumId, PhotoStatus.DELETED);
        givenAlbumWith(deleted);
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> service().create(command(List.of(deleted.getId()), deleted.getId())))
                .isInstanceOf(InvalidPostDataException.class);
        assertThatThrownBy(() -> service().create(command(List.of(missing), missing)))
                .isInstanceOf(InvalidPostDataException.class);
        verify(postRepository, never()).save(any());
    }

    private CreatePostService service() {
        return new CreatePostService(access,
                new PostPhotos(albumRepository, photoRepository, userQuery, fileStorage, postLikes), postRepository,
                clock);
    }

    private CreatePostCommand command(List<UUID> photoIds, UUID cover) {
        return new CreatePostCommand(me, eventId, "Cena", null, "Madrid", LAT, LON, photoIds, cover);
    }

    private void givenAlbumWith(Photo... photos) {
        when(albumRepository.findByEventId(eventId)).thenReturn(Optional.of(new Album(albumId, eventId, STARTS)));
        when(photoRepository.findAllByIds(anyCollection()))
                .thenAnswer(inv -> List.of(photos)
                        .stream()
                        .filter(p -> inv.<java.util.Collection<UUID>>getArgument(0)
                                .contains(p.getId()))
                        .toList());
    }

    private EventMember member() {
        Event event = new Event(eventId, me, "Cena", null, (short) 1, null, null, null, STARTS, ENDS,
                EventVisibility.PRIVATE, null, null, "EUR", EventStatus.ACTIVE, null, null);
        return new EventMember(event,
                new EventParticipant(eventId, me, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED, null, null,
                        null, null, null));
    }

    private static Photo photo(UUID albumId, PhotoStatus status) {
        UUID id = UUID.randomUUID();
        return new Photo(id, albumId, UUID.randomUUID(), "events/e/photos/" + id + ".jpg", "image/jpeg", 1000, 100,
                80, "LEHV6nWB2yk8pyo0adR*.7kCMdnj", status, 0, 0, STARTS, STARTS, MediaType.PHOTO, null,
                null, null);
    }

    private static Photo video(UUID albumId) {
        UUID id = UUID.randomUUID();
        return new Photo(id, albumId, UUID.randomUUID(), "events/e/photos/" + id + ".mp4", "video/mp4", 5_000_000,
                720, 1280, "LEHV6nWB2yk8pyo0adR*.7kCMdnj", PhotoStatus.READY, 0, 0, STARTS, STARTS, MediaType.VIDEO,
                12_000, "events/e/photos/" + id + "-poster.jpg", STARTS);
    }

    private static Post saved(Post post) {
        return new Post(UUID.randomUUID(), post.getAuthorId(), post.getEventId(), post.getTitle(),
                post.getDescription(),
                post.getPlaceName(), post.getLat(), post.getLon(), post.getPhotoIds(), post.getCoverPhotoId(),
                ENDS, ENDS);
    }
}
