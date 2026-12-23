package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.input.album.DeletePhotoCommand;
import com.revibe.backend.application.ports.input.album.DeletePhotoUseCase;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.Photo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeletePhotoService implements DeletePhotoUseCase {

    private final EventMemberAccess access;
    private final AlbumPhotoLookup photoLookup;
    private final PhotoRepositoryPort photoRepository;
    private final StoredFileRemover fileRemover;

    @Override
    @Transactional
    public void delete(DeletePhotoCommand command) {
        EventParticipant me = access.requireAccepted(command.eventId(), command.userId());
        Photo photo = photoLookup.require(command.eventId(), command.photoId());

        photo.deleteBy(command.userId(), me.isOrganizer());
        photoRepository.update(photo);
        // La fila se queda en DELETED (likes y comentarios cuelgan de ella); los ficheros se van
        photo.storedKeys().forEach(fileRemover::removeAfterCommit);
        log.info("Foto {} del evento {} borrada por {}", photo.getId(), command.eventId(), command.userId());
    }
}
