package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.AlbumNotOpenException;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * El álbum secreto de un evento (tabla album, uno por evento). Se crea junto con el evento. Cuándo se sube y cuándo se
 * revela lo deciden las horas del evento (ver AlbumPhase); las columnas unlock_at y visibility de V5 no se usan.
 */
@Getter
@AllArgsConstructor
public class Album {

    private UUID id; // lo genera la BD; null hasta guardar
    private UUID eventId;
    private Instant createdAt;

    public static Album forEvent(UUID eventId, Instant now) {
        return new Album(null, eventId, now);
    }

    /**
     * Se puede pedir subir fotos solo con el evento activo y entre startsAt y endsAt. Una subida pedida a tiempo se
     * puede confirmar después de endsAt (ver Photo.checkConfirmable): esto solo mira la petición.
     */
    public static void checkCanUpload(Event event, Instant now) {
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw AlbumNotOpenException.cancelled();
        }
        switch (AlbumPhase.of(event, now)) {
            case NOT_STARTED -> throw AlbumNotOpenException.notStarted();
            case REVEALED -> throw AlbumNotOpenException.ended();
            case OPEN -> {
                // se puede subir
            }
        }
    }
}
