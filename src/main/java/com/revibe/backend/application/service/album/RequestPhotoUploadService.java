package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.input.album.PhotoFileSpec;
import com.revibe.backend.application.ports.input.album.PhotoUploadTicket;
import com.revibe.backend.application.ports.input.album.RequestPhotoUploadCommand;
import com.revibe.backend.application.ports.input.album.RequestPhotoUploadUseCase;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoIdGeneratorPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.TooManyRequestsException;
import com.revibe.backend.domain.model.Album;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoUploadRules;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class RequestPhotoUploadService implements RequestPhotoUploadUseCase {

    private final EventMemberAccess access;
    private final AlbumRepositoryPort albumRepository;
    private final PhotoRepositoryPort photoRepository;
    private final PhotoIdGeneratorPort idGenerator;
    private final FileStoragePort fileStorage;
    private final RateLimiterPort rateLimiter;
    private final AlbumSettings settings;
    private final Clock clock;

    @Override
    @Transactional
    public List<PhotoUploadTicket> request(RequestPhotoUploadCommand command) {
        Instant now = Instant.now(clock);
        EventMember member = access.requireAcceptedMember(command.eventId(), command.userId());
        Event event = member.event();
        Album.checkCanUpload(event, now);

        PhotoUploadRules rules = settings.rules();
        List<PhotoFileSpec> files = command.files() == null ? List.of() : command.files();
        rules.checkBatchSize(files.size());
        // Solo cosas hechas con la cámara de la app durante el plan, nada de la galería del móvil
        files.forEach(file -> rules.checkCapturedAt(file.capturedAt(), event.getStartsAt(), event.getEndsAt(), now));

        rateLimiter.tryAcquire(RateLimit.ALBUM_UPLOAD_REQUESTS_PER_USER, command.userId().toString())
                .ifPresent(wait -> {
                    throw new TooManyRequestsException(wait);
                });

        // Bloquea el álbum: dos peticiones a la vez de la misma persona no pueden pasarse juntas del límite
        Album album = albumRepository.lockOrCreate(command.eventId(), now);
        List<Photo> photos = files.stream()
                .map(file -> Photo.pending(idGenerator.next(), command.eventId(), album.getId(), command.userId(),
                        file.toUpload(), rules, now))
                .toList();

        // Las subidas abandonadas que aún no ha limpiado el job no cuentan
        Instant pendingCutoff = now.minus(settings.pendingTtl());
        rules.checkPending(photoRepository.countPendingByUploader(album.getId(), command.userId(), pendingCutoff),
                photos.size());

        photoRepository.saveAll(photos);
        long videos = photos.stream().filter(Photo::isVideo).count();
        log.info("{} pide subir {} fotos y {} vídeos al álbum del evento {}", command.userId(),
                photos.size() - videos, videos, command.eventId());

        List<PhotoUploadTicket> tickets = new ArrayList<>(photos.size());
        for (int i = 0; i < photos.size(); i++) {
            tickets.add(ticket(photos.get(i), files.get(i)));
        }
        return tickets;
    }

    private PhotoUploadTicket ticket(Photo photo, PhotoFileSpec file) {
        PresignedUpload upload = fileStorage.createUploadUrl(photo.getStorageKey(), photo.getContentType(),
                photo.getSizeBytes());
        PresignedUpload poster = null;
        if (photo.isVideo()) {
            poster = fileStorage.createUploadUrl(photo.getPosterKey(), photo.posterContentType(),
                    file.posterSizeBytes());
        }
        return new PhotoUploadTicket(photo.getId(), upload, poster);
    }
}
