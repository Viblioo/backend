package com.revibe.backend.application.service.album;

import com.revibe.backend.application.ports.input.album.AlbumPage;
import com.revibe.backend.application.ports.input.album.GalleryPhotoView;
import com.revibe.backend.application.ports.input.album.GetAlbumQuery;
import com.revibe.backend.application.ports.input.album.GetAlbumUseCase;
import com.revibe.backend.application.ports.input.user.UserCardView;
import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.application.ports.output.album.GalleryCursor;
import com.revibe.backend.application.ports.output.album.PhotoQueryPort;
import com.revibe.backend.application.ports.output.album.PhotoSummary;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.application.service.event.EventMember;
import com.revibe.backend.application.service.event.EventMemberAccess;
import com.revibe.backend.domain.model.Album;
import com.revibe.backend.domain.model.AlbumPhase;
import com.revibe.backend.domain.model.Event;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetAlbumService implements GetAlbumUseCase {

    private final EventMemberAccess access;
    private final AlbumRepositoryPort albumRepository;
    private final PhotoQueryPort photoQuery;
    private final FileStoragePort fileStorage;
    private final AlbumSettings settings;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public AlbumPage get(GetAlbumQuery query) {
        EventMember member = access.requireAcceptedMember(query.eventId(), query.userId());
        Event event = member.event();
        AlbumPhase phase = AlbumPhase.of(event, Instant.now(clock));

        Optional<Album> album = albumRepository.findByEventId(query.eventId());
        if (album.isEmpty() || phase == AlbumPhase.NOT_STARTED) {
            return new AlbumPage(phase, event.getStartsAt(), event.getEndsAt(), 0, List.of(), null);
        }

        UUID albumId = album.get().getId();
        int limit = settings.resolvePageSize(query.limit());
        // Uno de más para saber si hay otra página sin hacer un COUNT
        List<PhotoSummary> rows = photoQuery.findGallery(albumId, query.userId(), query.after(), limit + 1);
        boolean hasMore = rows.size() > limit;
        List<PhotoSummary> page = hasMore ? rows.subList(0, limit) : rows;

        List<GalleryPhotoView> photos = page.stream().map(row -> toView(row, phase, query.userId())).toList();
        GalleryCursor next = null;
        if (hasMore) {
            PhotoSummary last = page.getLast();
            next = new GalleryCursor(last.uploadedAt(), last.id());
        }
        return new AlbumPage(phase, event.getStartsAt(), event.getEndsAt(), photoQuery.countReady(albumId), photos,
                next);
    }

    private GalleryPhotoView toView(PhotoSummary row, AlbumPhase phase, UUID viewerId) {
        // Antes de endsAt no sale ninguna URL de la foto o el vídeo real (ni de su portada), ni para quien lo subió:
        // solo el blurHash
        boolean reveal = phase.showsOriginals();
        String url = reveal ? fileStorage.getUrl(row.storageKey()) : null;
        String posterUrl = reveal ? fileStorage.getUrl(row.posterKey()) : null;
        UserCardView uploader = new UserCardView(row.uploader(), fileStorage.getUrl(row.uploader().avatarKey()));
        return new GalleryPhotoView(row.id(), uploader, row.width(), row.height(), row.blurHash(), url,
                row.likeCount(), row.commentCount(), row.likedByMe(), row.uploader().id().equals(viewerId),
                row.uploadedAt(), row.mediaType(), row.durationMs(), posterUrl);
    }
}
