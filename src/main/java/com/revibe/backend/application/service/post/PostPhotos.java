package com.revibe.backend.application.service.post;

import com.revibe.backend.application.ports.input.post.PostPhotoView;
import com.revibe.backend.application.ports.input.post.PostView;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostLikePort;
import com.revibe.backend.application.ports.output.post.PostStats;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.ports.output.user.PublicUser;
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

/**
 * Lo que comparten los casos de uso de publicaciones: comprobar que las fotos son del álbum del plan y montar la
 * respuesta (fotos, autor, likes y comentarios).
 */
@Component
@RequiredArgsConstructor
public class PostPhotos {

    private final AlbumRepositoryPort albumRepository;
    private final PhotoRepositoryPort photoRepository;
    private final UserQueryPort userQuery;
    private final FileStoragePort fileStorage;
    private final PostLikePort postLikes;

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
     * La publicación tal como la ve {@code viewerId}: las fotos que siguen en el álbum, en su orden (si se borró la
     * portada, la primera que quede), y sus likes y comentarios.
     */
    public PostView toView(Post post, UUID viewerId) {
        return toView(post, photoRepository.findAllByIds(post.getPhotoIds()), viewerId);
    }

    public PostView toView(Post post, List<Photo> loaded, UUID viewerId) {
        var author = userQuery.findActive(post.getAuthorId()).orElseThrow(UserNotFoundException::new);
        PostStats stats = postLikes.findStats(List.of(post.getId()), viewerId)
                .getOrDefault(post.getId(), PostStats.NONE);
        return toView(post, byId(loaded), toCard(author), stats);
    }

    /**
     * Varias publicaciones con una consulta para todas sus fotos, otra para sus autores y otra para sus likes y
     * comentarios, en el mismo orden. Se quedan fuera las de autores que ya no están ACTIVE.
     */
    public List<PostView> toViews(List<Post> posts, UUID viewerId) {
        Set<UUID> photoIds = posts.stream().flatMap(post -> post.getPhotoIds().stream()).collect(Collectors.toSet());
        Map<UUID, Photo> photos = byId(photoRepository.findAllByIds(photoIds));
        Set<UUID> authorIds = posts.stream().map(Post::getAuthorId).collect(Collectors.toSet());
        Map<UUID, UserCardView> authors = userQuery.findActiveByIds(authorIds)
                .stream()
                .collect(Collectors.toMap(PublicUser::id, this::toCard));
        Map<UUID, PostStats> stats = postLikes.findStats(posts.stream().map(Post::getId).toList(), viewerId);
        return posts.stream()
                .filter(post -> authors.containsKey(post.getAuthorId()))
                .map(post -> toView(post, photos, authors.get(post.getAuthorId()),
                        stats.getOrDefault(post.getId(), PostStats.NONE)))
                .toList();
    }

    UserCardView toCard(PublicUser user) {
        return new UserCardView(user, fileStorage.getUrl(user.avatarKey()));
    }

    private PostView toView(Post post, Map<UUID, Photo> byId, UserCardView author, PostStats stats) {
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
        return new PostView(post.getId(), author, post.getEventId(), post.getTitle(), post.getDescription(),
                post.getPlaceName(),
                post.getLat(), post.getLon(), cover, photos, stats.likeCount(), stats.commentCount(),
                stats.likedByMe(), post.getCreatedAt(), post.getUpdatedAt());
    }

    private static Map<UUID, Photo> byId(List<Photo> photos) {
        return photos.stream().collect(Collectors.toMap(Photo::getId, Function.identity()));
    }

    private PostPhotoView toPhotoView(Photo photo) {
        return new PostPhotoView(photo.getId(), photo.getMediaType(), photo.getWidth(), photo.getHeight(),
                photo.getBlurHash(), fileStorage.getUrl(photo.getStorageKey()), photo.getDurationMs(),
                fileStorage.getUrl(photo.getPosterKey()));
    }

    private static InvalidPostDataException notInAlbum() {
        return new InvalidPostDataException("photoIds", "Todas las fotos tienen que ser del álbum de ese plan");
    }
}
