package com.revibe.backend.application.service.album;

import static com.revibe.backend.application.service.album.AlbumFixtures.DURING;
import static com.revibe.backend.application.service.album.AlbumFixtures.ENDS;
import static com.revibe.backend.application.service.album.AlbumFixtures.HASH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadCommand;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.StoredObject;
import com.revibe.backend.application.ports.output.storage.VideoMetadataPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.PhotoNotFoundException;
import com.revibe.backend.domain.exception.PhotoRejectedException;
import com.revibe.backend.domain.exception.PhotoUploadExpiredException;
import com.revibe.backend.domain.exception.PhotoUploadNotCompletedException;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConfirmPhotoUploadServiceTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID albumId = UUID.randomUUID();
    private final UUID me = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private AlbumRepositoryPort albumRepository;
    @Mock
    private PhotoRepositoryPort photoRepository;
    @Mock
    private FileStoragePort fileStorage;
    @Mock
    private VideoMetadataPort videoMetadata;

    @BeforeEach
    void setUp() {
        when(albumRepository.findByEventId(eventId)).thenReturn(Optional.of(AlbumFixtures.album(albumId, eventId)));
    }

    @Test
    void checksTheFileAndPutsThePhotoInTheGallery() {
        Photo photo = givenPhoto(me, PhotoStatus.PROCESSING, DURING);
        when(fileStorage.stat(photo.getStorageKey())).thenReturn(Optional.of(new StoredObject(1000, "image/jpeg")));

        Photo confirmed = service(DURING.plusSeconds(20)).confirm(command(photo));

        assertThat(confirmed.getStatus()).isEqualTo(PhotoStatus.READY);
        assertThat(confirmed.getBlurHash()).isEqualTo(HASH);
        assertThat(confirmed.getUploadedAt()).isEqualTo(DURING.plusSeconds(20));
        verify(photoRepository).update(photo);
    }

    @Test
    void uploadAskedBeforeTheEndCanBeConfirmedAfter() {
        Photo photo = givenPhoto(me, PhotoStatus.PROCESSING, ENDS.minusSeconds(30));
        when(fileStorage.stat(photo.getStorageKey())).thenReturn(Optional.of(new StoredObject(1000, "image/jpeg")));

        assertThat(service(ENDS.plusSeconds(60)).confirm(command(photo)).getStatus()).isEqualTo(PhotoStatus.READY);
    }

    @Test
    void retryOfAConfirmedPhotoReturnsItAsIs() {
        Photo photo = givenPhoto(me, PhotoStatus.READY, DURING);

        assertThat(service(DURING).confirm(command(photo))).isSameAs(photo);
        verifyNoInteractions(fileStorage);
        verify(photoRepository, never()).update(photo);
    }

    @Test
    void notUploadedYet() {
        Photo photo = givenPhoto(me, PhotoStatus.PROCESSING, DURING);
        when(fileStorage.stat(photo.getStorageKey())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(DURING).confirm(command(photo)))
                .isInstanceOf(PhotoUploadNotCompletedException.class);
        assertThat(photo.isPending()).isTrue();
    }

    @Test
    void differentFileIsRejectedAndRemoved() {
        Photo photo = givenPhoto(me, PhotoStatus.PROCESSING, DURING);
        when(fileStorage.stat(photo.getStorageKey())).thenReturn(Optional.of(new StoredObject(999, "image/jpeg")));

        assertThatThrownBy(() -> service(DURING).confirm(command(photo))).isInstanceOf(PhotoRejectedException.class);
        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.REJECTED);
        verify(photoRepository).update(photo);
        verify(fileStorage).delete(photo.getStorageKey()); // sin transacción en el test: se borra al momento
    }

    @Test
    void someoneElsesUploadLooksMissing() {
        Photo photo = givenPhoto(UUID.randomUUID(), PhotoStatus.PROCESSING, DURING);

        assertThatThrownBy(() -> service(DURING).confirm(command(photo))).isInstanceOf(PhotoNotFoundException.class);
        verifyNoInteractions(fileStorage);
    }

    @Test
    void photoOfAnotherAlbumLooksMissing() {
        Photo photo = AlbumFixtures.photo(UUID.randomUUID(), eventId, me, PhotoStatus.PROCESSING, DURING);
        when(photoRepository.findById(photo.getId())).thenReturn(Optional.of(photo));

        assertThatThrownBy(() -> service(DURING).confirm(command(photo))).isInstanceOf(PhotoNotFoundException.class);
    }

    @Test
    void expiredUpload() {
        Photo photo = givenPhoto(me, PhotoStatus.PROCESSING, DURING);

        assertThatThrownBy(() -> service(DURING.plusSeconds(3601)).confirm(command(photo)))
                .isInstanceOf(PhotoUploadExpiredException.class);
        verifyNoInteractions(fileStorage);
    }

    @Test
    void videoKeepsTheDurationReadFromTheFile() {
        Photo video = givenVideo();
        givenStoredVideo(video);
        when(videoMetadata.durationMs(video.getStorageKey())).thenReturn(OptionalInt.of(12_345));

        Photo confirmed = service(DURING.plusSeconds(20)).confirm(command(video));

        assertThat(confirmed.getStatus()).isEqualTo(PhotoStatus.READY);
        assertThat(confirmed.getDurationMs()).isEqualTo(12_345); // la del fichero, no los 12.000 que dijo la app
        verify(photoRepository).update(video);
    }

    @Test
    void videoLongerThanAllowedIsRejectedWithItsPoster() {
        Photo video = givenVideo();
        givenStoredVideo(video);
        when(videoMetadata.durationMs(video.getStorageKey())).thenReturn(OptionalInt.of(45_000));

        assertThatThrownBy(() -> service(DURING).confirm(command(video))).isInstanceOf(PhotoRejectedException.class);
        assertThat(video.getStatus()).isEqualTo(PhotoStatus.REJECTED);
        verify(fileStorage).delete(video.getStorageKey());
        verify(fileStorage).delete(video.getPosterKey());
    }

    @Test
    void fileThatIsNotAnMp4IsRejected() {
        Photo video = givenVideo();
        givenStoredVideo(video);
        when(videoMetadata.durationMs(video.getStorageKey())).thenReturn(OptionalInt.empty());

        assertThatThrownBy(() -> service(DURING).confirm(command(video))).isInstanceOf(PhotoRejectedException.class);
        assertThat(video.getStatus()).isEqualTo(PhotoStatus.REJECTED);
    }

    @Test
    void videoWithoutItsPosterIsNotFinishedYet() {
        Photo video = givenVideo();
        when(fileStorage.stat(video.getStorageKey()))
                .thenReturn(Optional.of(new StoredObject(5_000_000, "video/mp4")));
        when(fileStorage.stat(video.getPosterKey())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(DURING).confirm(command(video)))
                .isInstanceOf(PhotoUploadNotCompletedException.class);
        assertThat(video.isPending()).isTrue();
        verifyNoInteractions(videoMetadata);
    }

    private Photo givenVideo() {
        Photo video = AlbumFixtures.video(albumId, eventId, me, DURING);
        when(photoRepository.findById(video.getId())).thenReturn(Optional.of(video));
        return video;
    }

    private void givenStoredVideo(Photo video) {
        when(fileStorage.stat(video.getStorageKey()))
                .thenReturn(Optional.of(new StoredObject(5_000_000, "video/mp4")));
        when(fileStorage.stat(video.getPosterKey())).thenReturn(Optional.of(new StoredObject(80_000, "image/jpeg")));
    }

    private Photo givenPhoto(UUID uploader, PhotoStatus status, Instant createdAt) {
        Photo photo = AlbumFixtures.photo(albumId, eventId, uploader, status, createdAt);
        when(photoRepository.findById(photo.getId())).thenReturn(Optional.of(photo));
        return photo;
    }

    private ConfirmPhotoUploadCommand command(Photo photo) {
        return new ConfirmPhotoUploadCommand(eventId, photo.getId(), me, 2048, 1536, HASH);
    }

    private ConfirmPhotoUploadService service(Instant now) {
        return new ConfirmPhotoUploadService(access, new AlbumPhotoLookup(albumRepository, photoRepository),
                photoRepository, fileStorage, videoMetadata, new StoredFileRemover(fileStorage),
                AlbumFixtures.settings(),
                Clock.fixed(now, ZoneOffset.UTC));
    }
}
