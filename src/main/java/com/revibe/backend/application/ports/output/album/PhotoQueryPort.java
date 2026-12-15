package com.revibe.backend.application.ports.output.album;

import java.util.List;
import java.util.UUID;
import org.springframework.lang.Nullable;

/** Lecturas de la galería junto con los datos públicos de quien subió cada foto. */
public interface PhotoQueryPort {

    /**
     * Fotos READY del álbum, de la más reciente a la más antigua por (uploadedAt, id), empezando después de
     * {@code after} (null = desde arriba). likedByMe es respecto a {@code viewerId}.
     */
    List<PhotoSummary> findGallery(UUID albumId, UUID viewerId, @Nullable
    GalleryCursor after, int limit);

    /** Cuántas fotos READY tiene el álbum. */
    int countReady(UUID albumId);
}
