package com.revibe.backend.application.service.album;

import static com.revibe.backend.application.service.album.AlbumFixtures.DURING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.input.album.DeletePhotoCommand;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.exception.PhotoDeleteNotAllowedException;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeletePhotoServiceTest {

    private final UUID eventId = UUID.randomUUID();
    private final UUID albumId = UUID.randomUUID();
    private final UUID me = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();

    @Mock
    private EventMemberAccess access;
    @Mock
    private AlbumRepositoryPort albumRepository;
    @Mock
    private PhotoRepositoryPort photoRepository;
    @Mock
    private FileStoragePort fileStorage;

    private DeletePhotoService service;

    @BeforeEach
    void setUp() {
        when(albumRepository.findByEventId(eventId)).thenReturn(Optional.of(AlbumFixtures.album(albumId, eventId)));
        service = new DeletePhotoService(access, new AlbumPhotoLookup(albumRepository, photoRepository),
                photoRepository, new StoredFileRemover(fileStorage));
    }

    @Test
    void uploaderDeletesTheirPhotoAndTheFileGoes() {
        Photo photo = givenPhoto(me);
        givenRole(ParticipantRole.MEMBER);

        service.delete(new DeletePhotoCommand(eventId, photo.getId(), me));

        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.DELETED);
        verify(photoRepository).update(photo);
        verify(fileStorage).delete(photo.getStorageKey());
    }

    @Test
    void deletingAVideoAlsoRemovesItsPoster() {
        Photo video = AlbumFixtures.video(albumId, eventId, me, AlbumFixtures.DURING);
        when(photoRepository.findById(video.getId())).thenReturn(Optional.of(video));
        givenRole(ParticipantRole.MEMBER);

        service.delete(new DeletePhotoCommand(eventId, video.getId(), me));

        verify(fileStorage).delete(video.getStorageKey());
        verify(fileStorage).delete(video.getPosterKey());
    }

    @Test
    void organizerDeletesSomeoneElsesPhoto() {
        Photo photo = givenPhoto(friend);
        givenRole(ParticipantRole.ADMIN);

        service.delete(new DeletePhotoCommand(eventId, photo.getId(), me));

        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.DELETED);
    }

    @Test
    void memberCannotDeleteSomeoneElsesPhoto() {
        Photo photo = givenPhoto(friend);
        givenRole(ParticipantRole.MEMBER);

        assertThatThrownBy(() -> service.delete(new DeletePhotoCommand(eventId, photo.getId(), me)))
                .isInstanceOf(PhotoDeleteNotAllowedException.class);
        verify(photoRepository, never()).update(any());
        verifyNoInteractions(fileStorage);
    }

    @Test
    void storageFailureDoesNotUndoTheDelete() {
        Photo photo = givenPhoto(me);
        givenRole(ParticipantRole.MEMBER);
        org.mockito.Mockito.doThrow(new IllegalStateException("caído")).when(fileStorage).delete(any());

        service.delete(new DeletePhotoCommand(eventId, photo.getId(), me));

        assertThat(photo.getStatus()).isEqualTo(PhotoStatus.DELETED);
    }

    private Photo givenPhoto(UUID uploader) {
        Photo photo = AlbumFixtures.photo(albumId, eventId, uploader, PhotoStatus.READY, DURING);
        when(photoRepository.findById(photo.getId())).thenReturn(Optional.of(photo));
        return photo;
    }

    private void givenRole(ParticipantRole role) {
        when(access.requireAccepted(eventId, me)).thenReturn(AlbumFixtures.participant(eventId, me, role));
    }
}
