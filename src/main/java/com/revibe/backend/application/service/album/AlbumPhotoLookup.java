package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.domain.exception.PhotoNotFoundException;
import com.revibe.backend.domain.model.Album;
import com.revibe.backend.domain.model.Photo;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Busca una foto comprobando que es del álbum de ese evento. Si no, 404 (como si no existiera). */
@Component
@RequiredArgsConstructor
public class AlbumPhotoLookup {

    private final AlbumRepositoryPort albumRepository;
    private final PhotoRepositoryPort photoRepository;

    public Photo require(UUID eventId, UUID photoId) {
        Album album = albumRepository.findByEventId(eventId).orElseThrow(PhotoNotFoundException::new);
        return photoRepository.findById(photoId)
                .filter(photo -> photo.getAlbumId().equals(album.getId()))
                .orElseThrow(PhotoNotFoundException::new);
    }
}
