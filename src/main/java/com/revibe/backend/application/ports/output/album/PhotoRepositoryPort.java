package com.revibe.backend.application.ports.output.album;

import com.revibe.backend.domain.model.Photo;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PhotoRepositoryPort {

    /** Inserta fotos nuevas (PROCESSING). Los ids ya vienen puestos. */
    void saveAll(List<Photo> photos);

    Optional<Photo> findById(UUID photoId);

    /** Las fotos de la lista que existen, en cualquier orden y en una consulta. Vacía si {@code photoIds} lo está. */
    List<Photo> findAllByIds(Collection<UUID> photoIds);

    /** Guarda el estado, medidas, blurHash y uploadedAt de una foto que ya existe. */
    void update(Photo photo);

    /** Subidas de esa persona en ese álbum aún sin confirmar y pedidas después de {@code createdAfter}. */
    int countPendingByUploader(UUID albumId, UUID uploaderId, Instant createdAfter);

    /** Fotos que ocupan sitio en el álbum: READY más PROCESSING pedidas después de {@code pendingCreatedAfter}. */
    int countActive(UUID albumId, Instant pendingCreatedAfter);

    /** Subidas PROCESSING pedidas antes de {@code createdBefore}, las más viejas primero. Como mucho {@code limit}. */
    List<Photo> findAbandoned(Instant createdBefore, int limit);

    /** Borra las filas (solo se usa con subidas abandonadas, que no tienen likes ni comentarios). */
    void deleteAll(Collection<UUID> photoIds);
}
