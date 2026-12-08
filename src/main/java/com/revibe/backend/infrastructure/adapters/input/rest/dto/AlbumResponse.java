package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.album.AlbumPage;
import com.revibe.backend.infrastructure.adapters.input.rest.GalleryCursorCodec;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** El álbum secreto: en qué fase está y una página de la galería. */
public record AlbumResponse(
        @Schema(description = "not_started (aún no empieza el plan), open (se sube y se ve borroso) o revealed (nítido)", example = "open")
        String phase,
        @Schema(description = "startsAt del plan: desde aquí se suben fotos")
        Instant opensAt,
        @Schema(description = "endsAt del plan: desde aquí se ven nítidas")
        Instant revealsAt,
        @Schema(description = "Fotos del álbum entero, no solo de esta página")
        int totalPhotos,
        List<GalleryPhotoResponse> photos,
        @Schema(description = "Para la página siguiente (?cursor=...). null si no hay más")
        String nextCursor) {

    public static AlbumResponse from(AlbumPage page) {
        return new AlbumResponse(page.phase().name().toLowerCase(Locale.ROOT), page.opensAt(), page.revealsAt(),
                page.totalPhotos(), page.photos().stream().map(GalleryPhotoResponse::from).toList(),
                GalleryCursorCodec.encode(page.nextCursor()));
    }
}
