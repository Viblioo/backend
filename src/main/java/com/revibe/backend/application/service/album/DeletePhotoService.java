package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.input.album.DeletePhotoCommand;
import com.revibe.backend.application.ports.input.album.DeletePhotoUseCase;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.EventParticipant;
import com.revibe.backend.domain.model.Photo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        // La fila se queda en DELETED (likes y comentarios cuelgan de ella); el fichero se va
        fileRemover.removeAfterCommit(photo.getStorageKey());
    }
}
