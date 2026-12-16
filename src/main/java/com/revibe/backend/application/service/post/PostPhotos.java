package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.PostPhotoView;
import com.revibe.backend.application.ports.input.post.PostView;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.UserQueryPort;
import com.revibe.backend.domain.exception.InvalidPostDataException;
import com.revibe.backend.domain.exception.UserNotFoundException;
import com.revibe.backend.domain.model.Album;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.Post;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Lo que comparten crear y editar: comprobar que las fotos son del álbum del plan y montar la respuesta. */
@Component
@RequiredArgsConstructor
public class PostPhotos {

    private final AlbumRepositoryPort albumRepository;
    private final PhotoRepositoryPort photoRepository;
    private final UserQueryPort userQuery;
    private final FileStoragePort fileStorage;

    /**
     * Todas las fotos existen, están en el álbum de {@code eventId} y siguen visibles (no borradas). Así una
     * publicación nunca mezcla fotos de dos planes. Si alguna falla, 400 sin decir cuál (no revela fotos de otros
     * álbumes).
     */
    public List<Photo> requireFromAlbum(UUID eventId, List<UUID> photoIds) {
        UUID albumId = albumRepository.findByEventId(eventId)
                .map(Album::getId)
                .orElseThrow(PostPhotos::notInAlbum);
        List<Photo> photos = photoRepository.findAllByIds(photoIds);
        boolean allValid = photos.size() == photoIds.size()
                && photos.stream().allMatch(p -> p.getAlbumId().equals(albumId) && p.isVisibleInGallery());
        if (!allValid) {
            throw notInAlbum();
        }
        return photos;
    }

    /** Los ids de {@code photoIds} que siguen visibles en el álbum (no borrados). */
    public Set<UUID> visibleIds(List<UUID> photoIds) {
        return photoRepository.findAllByIds(photoIds)
                .stream()
                .filter(Photo::isVisibleInGallery)
                .map(Photo::getId)
                .collect(Collectors.toSet());
    }

    /**
     * Las fotos de la publicación que siguen en el álbum, en su orden. Si se borró la portada, la primera que quede.
     */
    public PostView toView(Post post) {
        return toView(post, photoRepository.findAllByIds(post.getPhotoIds()));
    }

    public PostView toView(Post post, List<Photo> loaded) {
        Map<UUID, Photo> byId = loaded.stream().collect(Collectors.toMap(Photo::getId, Function.identity()));
        List<PostPhotoView> photos = post.getPhotoIds()
                .stream()
                .map(byId::get)
                .filter(photo -> photo != null && photo.isVisibleInGallery())
                .map(this::toPhotoView)
                .toList();
        PostPhotoView cover = photos.stream()
                .filter(photo -> photo.id().equals(post.getCoverPhotoId()))
                .findFirst()
                .orElse(photos.isEmpty() ? null : photos.getFirst());

        var author = userQuery.findActive(post.getAuthorId()).orElseThrow(UserNotFoundException::new);
        var authorCard = new UserCardView(author, fileStorage.getUrl(author.avatarKey()));
        return new PostView(post.getId(), authorCard, post.getEventId(), post.getTitle(), post.getPlaceName(),
                post.getLat(), post.getLon(), cover, photos, post.getCreatedAt(), post.getUpdatedAt());
    }

    private PostPhotoView toPhotoView(Photo photo) {
        return new PostPhotoView(photo.getId(), photo.getWidth(), photo.getHeight(), photo.getBlurHash(),
                fileStorage.getUrl(photo.getStorageKey()));
    }

    private static InvalidPostDataException notInAlbum() {
        return new InvalidPostDataException("photoIds", "Todas las fotos tienen que ser del álbum de ese plan");
    }
}
