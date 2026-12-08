package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.application.ports.output.album.GalleryCursor;
import com.revibe.backend.domain.model.AlbumPhase;
import java.time.Instant;
import java.util.List;
import org.springframework.lang.Nullable;

/**
 * Una página de la galería del álbum secreto.
 *
 * @param opensAt
 *            startsAt del evento: desde aquí se sube
 * @param revealsAt
 *            endsAt del evento: desde aquí se ven nítidas
 * @param totalPhotos
 *            fotos READY del álbum entero, no solo de esta página
 * @param nextCursor
 *            null si no hay más
 */
public record AlbumPage(AlbumPhase phase, Instant opensAt, Instant revealsAt, int totalPhotos,
        List<GalleryPhotoView> photos, @Nullable
        GalleryCursor nextCursor) {
}
