package com.revibe.backend.application.ports.output.album;

import com.revibe.backend.domain.model.Album;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AlbumRepositoryPort {

    /** Guarda un álbum nuevo (al crear el evento) y lo devuelve con id. */
    Album save(Album album);

    Optional<Album> findByEventId(UUID eventId);

    /**
     * El álbum del evento bloqueado hasta el final de la transacción (SELECT ... FOR UPDATE), creándolo antes si falta
     * (INSERT ... ON CONFLICT (event_id) DO NOTHING). Serializa las peticiones de subida de un mismo álbum para que los
     * límites se cuenten bien aunque lleguen a la vez.
     */
    Album lockOrCreate(UUID eventId, Instant now);
}
