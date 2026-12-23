package com.revibe.backend.application.service.album;

import static com.revibe.backend.application.service.album.AlbumFixtures.DURING;
import static com.revibe.backend.application.service.album.AlbumFixtures.ENDS;
import static com.revibe.backend.application.service.album.AlbumFixtures.STARTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.album.PhotoFileSpec;
import com.revibe.backend.application.ports.input.album.PhotoUploadTicket;
import com.revibe.backend.application.ports.input.album.RequestPhotoUploadCommand;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoIdGeneratorPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.AlbumLimitExceededException;
import com.revibe.backend.domain.exception.AlbumNotOpenException;
import com.revibe.backend.domain.exception.InvalidPhotoException;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.MediaType;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RequestPhotoUploadServiceTest {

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
    private PhotoIdGeneratorPort idGenerator;
    @Mock
    private FileStoragePort fileStorage;
    @Mock
    private RateLimiterPort rateLimiter;

    @Test
    void reservesPhotosAndSignsOneUrlEach() {
        givenMember(EventStatus.ACTIVE);
        when(albumRepository.lockOrCreate(eventId, DURING)).thenReturn(AlbumFixtures.album(albumId, eventId));
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        when(idGenerator.next()).thenReturn(first, second);
        Instant cutoff = DURING.minusSeconds(3600);
        when(photoRepository.countPendingByUploader(albumId, me, cutoff)).thenReturn(0);
        givenNotRateLimited();
        when(fileStorage.createUploadUrl(anyString(), anyString(), anyLong()))
                .thenAnswer(inv -> new PresignedUpload("https://s3/" + inv.getArgument(0), "PUT",
                        Map.of("Content-Type", inv.getArgument(1)), DURING.plusSeconds(900)));

        List<PhotoUploadTicket> tickets = service(DURING).request(command(
                PhotoFileSpec.photo("image/jpeg", 2_000_000, DURING), PhotoFileSpec.photo("image/heic", 3_000_000,
                        DURING)));

        assertThat(tickets).extracting(PhotoUploadTicket::photoId).containsExactly(first, second);
        assertThat(tickets.get(0).upload().url())
                .isEqualTo("https://s3/events/" + eventId + "/photos/" + first + ".jpg");
        assertThat(tickets.get(1).upload().headers()).containsEntry("Content-Type", "image/heic");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Photo>> saved = ArgumentCaptor.forClass(List.class);
        verify(photoRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).allSatisfy(photo -> {
            assertThat(photo.getStatus()).isEqualTo(PhotoStatus.PROCESSING);
            assertThat(photo.getAlbumId()).isEqualTo(albumId);
            assertThat(photo.getUploaderId()).isEqualTo(me);
        });
        verify(fileStorage).createUploadUrl("events/" + eventId + "/photos/" + second + ".heic", "image/heic",
                3_000_000);
    }

    @Test
    void closedBeforeStartAndAfterEnd() {
        givenMember(EventStatus.ACTIVE);

        assertThatThrownBy(() -> service(STARTS.minusSeconds(1)).request(command(jpeg())))
                .isInstanceOf(AlbumNotOpenException.class);
        assertThatThrownBy(() -> service(ENDS).request(command(jpeg()))).isInstanceOf(AlbumNotOpenException.class);
        verifyNoInteractions(albumRepository, photoRepository, fileStorage);
    }

    @Test
    void cancelledEventIsClosed() {
        givenMember(EventStatus.CANCELLED);

        assertThatThrownBy(() -> service(DURING).request(command(jpeg()))).isInstanceOf(AlbumNotOpenException.class);
        verifyNoInteractions(albumRepository);
    }

    @Test
    void tooManyFilesOrNoneAtAll() {
        givenMember(EventStatus.ACTIVE);
        PhotoFileSpec[] eleven = Collections.nCopies(11, jpeg()).toArray(PhotoFileSpec[]::new);

        assertThatThrownBy(() -> service(DURING).request(command(eleven))).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> service(DURING).request(new RequestPhotoUploadCommand(eventId, me, null)))
                .isInstanceOf(InvalidPhotoException.class);
        verifyNoInteractions(albumRepository);
    }

    @Test
    void invalidFileSavesNothing() {
        givenMember(EventStatus.ACTIVE);
        when(albumRepository.lockOrCreate(eventId, DURING)).thenReturn(AlbumFixtures.album(albumId, eventId));
        when(idGenerator.next()).thenReturn(UUID.randomUUID());
        givenNotRateLimited();

        assertThatThrownBy(() -> service(DURING).request(command(PhotoFileSpec.photo("image/gif", 10, DURING))))
                .isInstanceOf(InvalidPhotoException.class);
        verify(photoRepository, never()).saveAll(any());
    }

    @Test
    void limitsAreCheckedBeforeSaving() {
        givenMember(EventStatus.ACTIVE);
        when(albumRepository.lockOrCreate(eventId, DURING)).thenReturn(AlbumFixtures.album(albumId, eventId));
        when(idGenerator.next()).thenReturn(UUID.randomUUID());
        when(photoRepository.countPendingByUploader(eq(albumId), eq(me), any())).thenReturn(20);
        givenNotRateLimited();

        assertThatThrownBy(() -> service(DURING).request(command(jpeg())))
                .isInstanceOf(AlbumLimitExceededException.class);
        verify(photoRepository, never()).saveAll(any());
        verifyNoInteractions(fileStorage);
    }

    @Test
    void videoGetsAnUrlForItselfAndAnotherForItsPoster() {
        givenMember(EventStatus.ACTIVE);
        when(albumRepository.lockOrCreate(eventId, DURING)).thenReturn(AlbumFixtures.album(albumId, eventId));
        UUID id = UUID.randomUUID();
        when(idGenerator.next()).thenReturn(id);
        givenNotRateLimited();
        when(fileStorage.createUploadUrl(anyString(), anyString(), anyLong()))
                .thenAnswer(inv -> new PresignedUpload("https://s3/" + inv.getArgument(0), "PUT",
                        Map.of("Content-Type", inv.getArgument(1)), DURING.plusSeconds(900)));

        PhotoUploadTicket ticket = service(DURING)
                .request(command(new PhotoFileSpec("video/mp4", 9_000_000, 12_400, "image/jpeg", 80_000L, DURING)))
                .getFirst();

        assertThat(ticket.upload().url()).isEqualTo("https://s3/events/" + eventId + "/photos/" + id + ".mp4");
        assertThat(ticket.posterUpload()).isNotNull();
        assertThat(ticket.posterUpload().url())
                .isEqualTo("https://s3/events/" + eventId + "/photos/" + id + "-poster.jpg");
        verify(fileStorage).createUploadUrl("events/" + eventId + "/photos/" + id + "-poster.jpg", "image/jpeg",
                80_000L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Photo>> saved = ArgumentCaptor.forClass(List.class);
        verify(photoRepository).saveAll(saved.capture());
        Photo video = saved.getValue().getFirst();
        assertThat(video.getMediaType()).isEqualTo(MediaType.VIDEO);
        assertThat(video.getDurationMs()).isEqualTo(12_400);
        assertThat(video.getCapturedAt()).isEqualTo(DURING);
    }

    @Test
    void photosNotTakenWithTheCameraDuringThePlanAreRefused() {
        givenMember(EventStatus.ACTIVE);

        // Sin hora, de antes de empezar el plan, o de hace más de 10 minutos (sacada de la galería)
        for (Instant capturedAt : new Instant[]{null, STARTS.minusSeconds(60), DURING.minus(Duration.ofMinutes(12))}) {
            assertThatThrownBy(() -> service(DURING).request(command(PhotoFileSpec.photo("image/jpeg", 1000,
                    capturedAt)))).as(String.valueOf(capturedAt))
                    .isInstanceOf(InvalidPhotoException.class)
                    .extracting("field")
                    .isEqualTo("capturedAt");
        }
        verifyNoInteractions(albumRepository, photoRepository, fileStorage);
    }

    @Test
    void tooManyRequestsInAMinute() {
        givenMember(EventStatus.ACTIVE);
        when(rateLimiter.tryAcquire(RateLimit.ALBUM_UPLOAD_REQUESTS_PER_USER, me.toString()))
                .thenReturn(Optional.of(Duration.ofSeconds(40)));

        assertThatThrownBy(() -> service(DURING).request(command(jpeg())))
                .isInstanceOf(TooManyRequestsException.class);
        verifyNoInteractions(albumRepository, photoRepository, fileStorage);
    }

    private void givenNotRateLimited() {
        when(rateLimiter.tryAcquire(RateLimit.ALBUM_UPLOAD_REQUESTS_PER_USER, me.toString()))
                .thenReturn(Optional.empty());
    }

    private void givenMember(EventStatus status) {
        when(access.requireAcceptedMember(eventId, me)).thenReturn(new EventMember(
                AlbumFixtures.event(eventId, status), AlbumFixtures.participant(eventId, me, ParticipantRole.MEMBER)));
    }

    private RequestPhotoUploadCommand command(PhotoFileSpec... files) {
        return new RequestPhotoUploadCommand(eventId, me, List.of(files));
    }

    private static PhotoFileSpec jpeg() {
        return PhotoFileSpec.photo("image/jpeg", 1000, DURING);
    }

    private RequestPhotoUploadService service(Instant now) {
        return new RequestPhotoUploadService(access, albumRepository, photoRepository, idGenerator, fileStorage,
                rateLimiter, AlbumFixtures.settings(), Clock.fixed(now, ZoneOffset.UTC));
    }
}
