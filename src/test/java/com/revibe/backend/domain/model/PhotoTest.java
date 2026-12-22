package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.AlbumLimitExceededException;
import com.revibe.backend.domain.exception.InvalidPhotoException;
import com.revibe.backend.domain.exception.PhotoDeleteNotAllowedException;
import com.revibe.backend.domain.exception.PhotoNotFoundException;
import com.revibe.backend.domain.exception.PhotoUploadExpiredException;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PhotoTest {

    private static final Instant NOW = Instant.parse("2026-12-12T21:00:00Z");
    private static final Duration TTL = Duration.ofHours(1);
    // Hash de ejemplo de blurha.sh (4x3 componentes)
    private static final String HASH = "LEHV6nWB2yk8pyo0adR*.7kCMdnj";
    private static final PhotoUploadRules RULES = new PhotoUploadRules(
            Set.of("image/jpeg", "image/png", "image/webp", "image/heic", "video/mp4"), 15 * 1024 * 1024,
            40 * 1024 * 1024, Duration.ofSeconds(30), 20, 10, Duration.ofMinutes(10));
    private static final Instant STARTS = NOW.minusSeconds(3600);
    private static final Instant ENDS = NOW.plusSeconds(3600);

    private final UUID eventId = UUID.randomUUID();
    private final UUID albumId = UUID.randomUUID();
    private final UUID uploader = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @Test
    void pendingGetsServerKeyAndNormalizedType() {
        UUID id = UUID.randomUUID();
        Photo photo = Photo.pending(id, eventId, albumId, uploader,
                MediaUpload.photo("Image/JPEG; q=1", 2_000_000, NOW), RULES, NOW);

        assertThat(photo.getStorageKey()).isEqualTo("events/" + eventId + "/photos/" + id + ".jpg");
        assertThat(photo.getContentType()).isEqualTo("image/jpeg");
        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.PROCESSING);
        assertThat(photo.getUploadedAt()).isNull();
        assertThat(photo.getMediaType()).isEqualTo(MediaType.PHOTO);
        assertThat(photo.getPosterKey()).isNull();
        assertThat(photo.storedKeys()).containsExactly(photo.getStorageKey());
    }

    @Test
    void videoGetsItsPosterKeyNextToIt() {
        UUID id = UUID.randomUUID();
        Photo video = Photo.pending(id, eventId, albumId, uploader, video(9_000_000, 12_000), RULES, NOW);

        assertThat(video.getMediaType()).isEqualTo(MediaType.VIDEO);
        assertThat(video.getStorageKey()).isEqualTo("events/" + eventId + "/photos/" + id + ".mp4");
        assertThat(video.getPosterKey()).isEqualTo("events/" + eventId + "/photos/" + id + "-poster.jpg");
        assertThat(video.posterContentType()).isEqualTo("image/jpeg");
        assertThat(video.getDurationMs()).isEqualTo(12_000);
        assertThat(video.storedKeys()).containsExactly(video.getStorageKey(), video.getPosterKey());
    }

    @Test
    void videoRules() {
        // Más de 30 s, sin duración, demasiado grande, sin portada o con portada que no es una imagen
        assertThatThrownBy(() -> pendingVideo(video(1000, 30_001))).isInstanceOf(InvalidPhotoException.class)
                .extracting("field")
                .isEqualTo("durationMs");
        assertThatThrownBy(() -> pendingVideo(video(1000, null))).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> pendingVideo(video(40 * 1024 * 1024 + 1, 1000)))
                .isInstanceOf(InvalidPhotoException.class)
                .extracting("field")
                .isEqualTo("sizeBytes");
        assertThatThrownBy(() -> pendingVideo(new MediaUpload("video/mp4", 1000, 1000, null, null, NOW)))
                .isInstanceOf(InvalidPhotoException.class)
                .extracting("field")
                .isEqualTo("poster.contentType");
        assertThatThrownBy(() -> pendingVideo(new MediaUpload("video/mp4", 1000, 1000, "image/jpeg",
                PhotoUploadRules.MAX_POSTER_BYTES + 1, NOW))).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> pendingVideo(new MediaUpload("video/quicktime", 1000, 1000, "image/jpeg", 10L, NOW)))
                .isInstanceOf(InvalidPhotoException.class)
                .extracting("field")
                .isEqualTo("contentType");
        // Un vídeo de 15 MB sí cabe aunque supere el máximo de las fotos
        assertThatCode(() -> pendingVideo(video(15 * 1024 * 1024 + 1, 30_000))).doesNotThrowAnyException();
    }

    @Test
    void videoConfirmsWithTheDurationOfTheFile() {
        Photo video = pendingVideo(video(1000, 12_000));

        assertThatThrownBy(() -> video.confirm(720, 1280, HASH, NOW)).isInstanceOf(IllegalStateException.class);
        video.confirmVideo(720, 1280, HASH, 12_480, NOW);

        assertThat(video.getStatus()).isEqualTo(PhotoStatus.READY);
        assertThat(video.getDurationMs()).isEqualTo(12_480);
        assertThatThrownBy(() -> ready().confirmVideo(1, 1, HASH, 1000, NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void videoDurationToleranceWhenReadFromTheFile() {
        assertThat(RULES.acceptsVideoDuration(30_000)).isTrue();
        assertThat(RULES.acceptsVideoDuration(31_000)).isTrue();
        assertThat(RULES.acceptsVideoDuration(31_001)).isFalse();
        assertThat(RULES.acceptsVideoDuration(0)).isFalse();
    }

    @Test
    void onlyMediaJustTakenDuringThePlan() {
        assertThatCode(() -> RULES.checkCapturedAt(NOW.minusSeconds(30), STARTS, ENDS, NOW))
                .doesNotThrowAnyException();
        // El reloj del móvil puede ir un poco adelantado
        assertThatCode(() -> RULES.checkCapturedAt(NOW.plusSeconds(30), STARTS, ENDS, NOW))
                .doesNotThrowAnyException();

        for (Instant bad : new Instant[]{null, NOW.plusSeconds(120), STARTS.minusSeconds(1),
                NOW.minus(Duration.ofMinutes(12))}) {
            assertThatThrownBy(() -> RULES.checkCapturedAt(bad, STARTS, ENDS, NOW)).as(String.valueOf(bad))
                    .isInstanceOf(InvalidPhotoException.class)
                    .extracting("field")
                    .isEqualTo("capturedAt");
        }
    }

    @Test
    void rejectsBadTypeOrSize() {
        assertThatThrownBy(() -> pending("image/gif", 1000)).isInstanceOf(InvalidPhotoException.class)
                .extracting("field")
                .isEqualTo("contentType");
        assertThatThrownBy(() -> pending(null, 1000)).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> pending("image/png", 0)).isInstanceOf(InvalidPhotoException.class)
                .extracting("field")
                .isEqualTo("sizeBytes");
        assertThatThrownBy(() -> pending("image/png", 15 * 1024 * 1024 + 1))
                .isInstanceOf(InvalidPhotoException.class);
    }

    @Test
    void confirmMakesItReady() {
        Photo photo = pending("image/webp", 1000);
        photo.confirm(2048, 1536, HASH, NOW.plusSeconds(30));

        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.READY);
        assertThat(photo.getUploadedAt()).isEqualTo(NOW.plusSeconds(30));
        assertThat(photo.getBlurHash()).isEqualTo(HASH);
        assertThat(photo.isVisibleInGallery()).isTrue();
    }

    @Test
    void confirmValidatesSizeAndBlurHash() {
        Photo photo = pending("image/jpeg", 1000);

        assertThatThrownBy(() -> photo.confirm(0, 10, HASH, NOW)).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> photo.confirm(10, Photo.MAX_DIMENSION + 1, HASH, NOW))
                .isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> photo.confirm(10, 10, "nope", NOW)).isInstanceOf(InvalidPhotoException.class)
                .extracting("field")
                .isEqualTo("blurHash");
        assertThat(photo.isPending()).isTrue();
    }

    @Test
    void cannotConfirmTwice() {
        Photo photo = pending("image/jpeg", 1000);
        photo.confirm(10, 10, HASH, NOW);

        assertThatThrownBy(() -> photo.confirm(10, 10, HASH, NOW)).isInstanceOf(PhotoNotFoundException.class);
    }

    @Test
    void onlyUploaderConfirmsBeforeExpiry() {
        Photo photo = pending("image/jpeg", 1000);

        assertThatCode(() -> photo.checkConfirmable(uploader, NOW.plus(TTL), TTL)).doesNotThrowAnyException();
        assertThatThrownBy(() -> photo.checkConfirmable(other, NOW, TTL)).isInstanceOf(PhotoNotFoundException.class);
        assertThatThrownBy(() -> photo.checkConfirmable(uploader, NOW.plus(TTL).plusSeconds(1), TTL))
                .isInstanceOf(PhotoUploadExpiredException.class);
    }

    @Test
    void storedObjectMustMatch() {
        Photo photo = pending("image/jpeg", 1000);

        assertThat(photo.matchesStoredObject(1000, "image/jpeg")).isTrue();
        assertThat(photo.matchesStoredObject(1000, "IMAGE/JPEG")).isTrue();
        assertThat(photo.matchesStoredObject(1001, "image/jpeg")).isFalse();
        assertThat(photo.matchesStoredObject(1000, "image/png")).isFalse();
        assertThat(photo.matchesStoredObject(1000, null)).isFalse();
    }

    @Test
    void rejectOnlyWhilePending() {
        Photo photo = pending("image/jpeg", 1000);
        photo.reject();

        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.REJECTED);
        assertThatThrownBy(photo::reject).isInstanceOf(PhotoNotFoundException.class);
    }

    @Test
    void deleteByUploaderOrOrganizer() {
        Photo mine = ready();
        mine.deleteBy(uploader, false);
        assertThat(mine.getStatus()).isEqualTo(PhotoStatus.DELETED);

        Photo byOrganizer = ready();
        byOrganizer.deleteBy(other, true);
        assertThat(byOrganizer.getStatus()).isEqualTo(PhotoStatus.DELETED);

        assertThatThrownBy(() -> ready().deleteBy(other, false)).isInstanceOf(PhotoDeleteNotAllowedException.class);
        assertThatThrownBy(() -> mine.deleteBy(uploader, false)).isInstanceOf(PhotoNotFoundException.class);
    }

    @Test
    void originalOnlyWhenRevealed() {
        Photo photo = ready();

        assertThat(photo.canShowOriginal(AlbumPhase.OPEN)).isFalse();
        assertThat(photo.canShowOriginal(AlbumPhase.REVEALED)).isTrue();
        assertThat(pending("image/jpeg", 1000).canShowOriginal(AlbumPhase.REVEALED)).isFalse();
    }

    @Test
    void abandonedAfterTtl() {
        Photo photo = pending("image/jpeg", 1000);

        assertThat(photo.isAbandoned(NOW.plus(TTL), TTL)).isFalse();
        assertThat(photo.isAbandoned(NOW.plus(TTL).plusSeconds(1), TTL)).isTrue();
        assertThat(ready().isAbandoned(NOW.plus(TTL).plusSeconds(1), TTL)).isFalse();
    }

    @Test
    void batchAndLimits() {
        assertThatThrownBy(() -> RULES.checkBatchSize(0)).isInstanceOf(InvalidPhotoException.class);
        assertThatThrownBy(() -> RULES.checkBatchSize(11)).isInstanceOf(InvalidPhotoException.class);
        assertThatCode(() -> RULES.checkBatchSize(10)).doesNotThrowAnyException();

        // Sin límite de fotos por álbum: solo de subidas a medias a la vez
        assertThatCode(() -> RULES.checkPending(10, 10)).doesNotThrowAnyException();
        assertThatThrownBy(() -> RULES.checkPending(11, 10)).isInstanceOf(AlbumLimitExceededException.class)
                .hasMessageContaining("a la vez");
    }

    @Test
    void rulesRejectTypesWithoutExtension() {
        assertThatThrownBy(() -> new PhotoUploadRules(Set.of("image/gif"), 1, 1, Duration.ofSeconds(1), 1, 1,
                Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void statusDbValues() {
        assertThat(PhotoStatus.PROCESSING.dbValue()).isEqualTo("processing");
        assertThat(PhotoStatus.fromDb("ready")).isEqualTo(PhotoStatus.READY);
        assertThat(MediaType.VIDEO.dbValue()).isEqualTo("video");
        assertThat(MediaType.fromDb("photo")).isEqualTo(MediaType.PHOTO);
    }

    private Photo pending(String type, long size) {
        return Photo.pending(UUID.randomUUID(), eventId, albumId, uploader, MediaUpload.photo(type, size, NOW), RULES,
                NOW);
    }

    private Photo pendingVideo(MediaUpload upload) {
        return Photo.pending(UUID.randomUUID(), eventId, albumId, uploader, upload, RULES, NOW);
    }

    private static MediaUpload video(long size, Integer durationMs) {
        return new MediaUpload("video/mp4", size, durationMs, "image/jpeg", 80_000L, NOW);
    }

    private Photo ready() {
        Photo photo = pending("image/jpeg", 1000);
        photo.confirm(100, 100, HASH, NOW);
        return photo;
    }
}
