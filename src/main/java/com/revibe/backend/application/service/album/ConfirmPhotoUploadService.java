package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadCommand;
import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadUseCase;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.StoredObject;
import com.revibe.backend.application.ports.output.storage.VideoMetadataPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.PhotoRejectedException;
import com.revibe.backend.domain.exception.PhotoUploadNotCompletedException;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import com.revibe.backend.domain.model.PhotoUploadRules;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.OptionalInt;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConfirmPhotoUploadService implements ConfirmPhotoUploadUseCase {

    private final EventMemberAccess access;
    private final AlbumPhotoLookup photoLookup;
    private final PhotoRepositoryPort photoRepository;
    private final FileStoragePort fileStorage;
    private final VideoMetadataPort videoMetadata;
    private final StoredFileRemover fileRemover;
    private final AlbumSettings settings;
    private final Clock clock;

    /** Un rechazo se guarda aunque la petición acabe en 422: por eso no hace rollback con PhotoRejectedException. */
    @Override
    @Transactional(noRollbackFor = PhotoRejectedException.class)
    public Photo confirm(ConfirmPhotoUploadCommand command) {
        access.requireAccepted(command.eventId(), command.userId());
        Photo photo = photoLookup.require(command.eventId(), command.photoId());

        // Reintento de la app (se perdió la respuesta): misma foto, sin volver a comprobar
        if (photo.getStatus() == PhotoStatus.READY && photo.getUploaderId().equals(command.userId())) {
            return photo;
        }

        Instant now = Instant.now(clock);
        photo.checkConfirmable(command.userId(), now, settings.pendingTtl());

        StoredObject stored = fileStorage.stat(photo.getStorageKey())
                .orElseThrow(PhotoUploadNotCompletedException::new);
        if (!photo.matchesStoredObject(stored.sizeBytes(), stored.contentType())) {
            throw reject(photo, command, "el fichero subido (%d bytes, %s) no es el que se pidió"
                    .formatted(stored.sizeBytes(), stored.contentType()));
        }

        if (!photo.isVideo()) {
            photo.confirm(command.width(), command.height(), command.blurHash(), now);
            photoRepository.update(photo);
            log.info("Foto {} subida al álbum del evento {} por {}", photo.getId(), command.eventId(),
                    command.userId());
            return photo;
        }

        StoredObject poster = fileStorage.stat(photo.getPosterKey())
                .orElseThrow(PhotoUploadNotCompletedException::new);
        if (!Objects.equals(PhotoUploadRules.normalize(poster.contentType()), photo.posterContentType())
                || poster.sizeBytes() > PhotoUploadRules.MAX_POSTER_BYTES) {
            throw reject(photo, command, "la portada no es válida");
        }
        // La duración se lee del propio fichero: la que dijo la app no vale para nada aquí
        OptionalInt durationMs = videoMetadata.durationMs(photo.getStorageKey());
        if (durationMs.isEmpty() || !settings.rules().acceptsVideoDuration(durationMs.getAsInt())) {
            throw reject(photo, command, durationMs.isEmpty()
                    ? "no es un MP4 válido"
                    : "dura %d ms, más de lo permitido".formatted(durationMs.getAsInt()));
        }

        photo.confirmVideo(command.width(), command.height(), command.blurHash(), durationMs.getAsInt(), now);
        photoRepository.update(photo);
        log.info("Vídeo {} de {} ms subido al álbum del evento {} por {}", photo.getId(), durationMs.getAsInt(),
                command.eventId(), command.userId());
        return photo;
    }

    /** Lo subido no vale: se descarta y se borran sus ficheros cuando se guarde el rechazo. */
    private PhotoRejectedException reject(Photo photo, ConfirmPhotoUploadCommand command, String reason) {
        photo.reject();
        photoRepository.update(photo);
        photo.storedKeys().forEach(fileRemover::removeAfterCommit);
        log.warn("{} {} del evento {} rechazado: {}", photo.isVideo() ? "Vídeo" : "Foto", photo.getId(),
                command.eventId(), reason);
        return new PhotoRejectedException();
    }
}
