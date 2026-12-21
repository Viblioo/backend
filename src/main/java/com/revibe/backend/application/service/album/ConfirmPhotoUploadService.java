package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadCommand;
import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadUseCase;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.storage.StoredObject;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.PhotoRejectedException;
import com.revibe.backend.domain.exception.PhotoUploadNotCompletedException;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import java.time.Clock;
import java.time.Instant;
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
            photo.reject();
            photoRepository.update(photo);
            fileRemover.removeAfterCommit(photo.getStorageKey());
            log.warn("Foto {} del evento {} rechazada: el fichero subido ({} bytes, {}) no es el que se pidió",
                    photo.getId(), command.eventId(), stored.sizeBytes(), stored.contentType());
            throw new PhotoRejectedException();
        }

        photo.confirm(command.width(), command.height(), command.blurHash(), now);
        photoRepository.update(photo);
        log.info("Foto {} subida al álbum del evento {} por {}", photo.getId(), command.eventId(), command.userId());
        return photo;
    }
}
