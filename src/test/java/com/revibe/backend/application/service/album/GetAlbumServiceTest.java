package com.revibe.backend.application.service.album;

import static com.revibe.backend.application.service.album.AlbumFixtures.DURING;
import static com.revibe.backend.application.service.album.AlbumFixtures.ENDS;
import static com.revibe.backend.application.service.album.AlbumFixtures.STARTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.album.AlbumPage;
import com.revibe.backend.application.ports.input.album.GalleryPhotoView;
import com.revibe.backend.application.ports.input.album.GetAlbumQuery;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.GalleryCursor;
import com.revibe.backend.application.ports.output.album.PhotoQueryPort;
import com.revibe.backend.application.ports.output.album.PhotoSummary;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.AlbumPhase;
import com.revibe.backend.domain.model.MediaType;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GetAlbumServiceTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID albumId = UUID.randomUUID();
    private final UUID me = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private AlbumRepositoryPort albumRepository;
    @Mock
    private PhotoQueryPort photoQuery;
    @Mock
    private FileStoragePort fileStorage;

    @BeforeEach
    void setUp() {
        when(access.requireAcceptedMember(eventId, me)).thenReturn(AlbumFixtures.member(eventId, me));
        when(albumRepository.findByEventId(eventId)).thenReturn(Optional.of(AlbumFixtures.album(albumId, eventId)));
        when(fileStorage.getUrl(anyString())).thenAnswer(inv -> "https://signed/" + inv.getArgument(0));
    }

    @Test
    void duringThePlanEveryoneSeesEveryPhotoBlurredEvenTheirOwn() {
        PhotoSummary mine = AlbumFixtures.summary(me, DURING.minusSeconds(10));
        PhotoSummary theirs = AlbumFixtures.summary(friend, DURING.minusSeconds(20));
        when(photoQuery.findGallery(albumId, me, null, 31)).thenReturn(List.of(mine, theirs));
        when(photoQuery.countReady(albumId)).thenReturn(2);

        AlbumPage page = service(DURING).get(new GetAlbumQuery(eventId, me, null, null));

        assertThat(page.phase()).isEqualTo(AlbumPhase.OPEN);
        assertThat(page.opensAt()).isEqualTo(STARTS);
        assertThat(page.revealsAt()).isEqualTo(ENDS);
        assertThat(page.totalPhotos()).isEqualTo(2);
        assertThat(page.photos()).extracting(GalleryPhotoView::url).containsOnlyNulls();
        assertThat(page.photos()).extracting(GalleryPhotoView::blurHash).doesNotContainNull();
        assertThat(page.photos()).extracting(GalleryPhotoView::mine).containsExactly(true, false);
        assertThat(page.nextCursor()).isNull();
        // Ni una URL de foto firmada: solo los avatares
        verify(fileStorage, never()).getUrl(startsWith("events/"));
    }

    @Test
    void whenThePlanEndsTheyAreRevealed() {
        PhotoSummary photo = AlbumFixtures.summary(friend, DURING);
        when(photoQuery.findGallery(albumId, me, null, 31)).thenReturn(List.of(photo));

        AlbumPage page = service(ENDS).get(new GetAlbumQuery(eventId, me, null, null));

        assertThat(page.phase()).isEqualTo(AlbumPhase.REVEALED);
        assertThat(page.photos().getFirst().url()).isEqualTo("https://signed/" + photo.storageKey());
        assertThat(page.photos().getFirst().uploader().avatarUrl()).isEqualTo("https://signed/avatars/ana.jpg");
    }

    @Test
    void videosShowTheirDurationButNoPosterUntilTheEnd() {
        PhotoSummary video = AlbumFixtures.videoSummary(friend, DURING.minusSeconds(5));
        when(photoQuery.findGallery(albumId, me, null, 31)).thenReturn(List.of(video));

        GalleryPhotoView during = service(DURING).get(new GetAlbumQuery(eventId, me, null, null)).photos().getFirst();
        assertThat(during.mediaType()).isEqualTo(MediaType.VIDEO);
        assertThat(during.durationMs()).isEqualTo(12_000);
        assertThat(during.url()).isNull();
        assertThat(during.posterUrl()).isNull();

        GalleryPhotoView after = service(ENDS).get(new GetAlbumQuery(eventId, me, null, null)).photos().getFirst();
        assertThat(after.url()).isEqualTo("https://signed/" + video.storageKey());
        assertThat(after.posterUrl()).isEqualTo("https://signed/" + video.posterKey());
    }

    @Test
    void cursorPointsToTheLastPhotoOfThePage() {
        PhotoSummary a = AlbumFixtures.summary(friend, DURING.minusSeconds(1));
        PhotoSummary b = AlbumFixtures.summary(friend, DURING.minusSeconds(2));
        PhotoSummary c = AlbumFixtures.summary(friend, DURING.minusSeconds(3));
        GalleryCursor after = new GalleryCursor(DURING, UUID.randomUUID());
        when(photoQuery.findGallery(albumId, me, after, 3)).thenReturn(List.of(a, b, c));

        AlbumPage page = service(DURING).get(new GetAlbumQuery(eventId, me, after, 2));

        assertThat(page.photos()).extracting(GalleryPhotoView::id).containsExactly(a.id(), b.id());
        assertThat(page.nextCursor()).isEqualTo(new GalleryCursor(b.uploadedAt(), b.id()));
    }

    @Test
    void beforeTheStartThereIsNothingToShow() {
        AlbumPage page = service(STARTS.minusSeconds(1)).get(new GetAlbumQuery(eventId, me, null, null));

        assertThat(page.phase()).isEqualTo(AlbumPhase.NOT_STARTED);
        assertThat(page.photos()).isEmpty();
        verifyNoInteractions(photoQuery);
    }

    @Test
    void eventWithoutAlbumRowShowsAnEmptyGallery() {
        when(albumRepository.findByEventId(eventId)).thenReturn(Optional.empty());

        AlbumPage page = service(DURING).get(new GetAlbumQuery(eventId, me, null, null));

        assertThat(page.phase()).isEqualTo(AlbumPhase.OPEN);
        assertThat(page.totalPhotos()).isZero();
        verifyNoInteractions(photoQuery);
    }

    private GetAlbumService service(Instant now) {
        return new GetAlbumService(access, albumRepository, photoQuery, fileStorage, AlbumFixtures.settings(),
                Clock.fixed(now, ZoneOffset.UTC));
    }
}
