package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidPostDataException;
import com.revibe.backend.domain.exception.NotPostAuthorException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.lang.Nullable;

/**
 * Una publicación (tabla post): fotos elegidas del álbum de un evento, una de ellas de portada, con título, lugar y una
 * descripción opcional. Las fotos son siempre de un único evento; que de verdad estén en su álbum lo comprueba el
 * servicio, que es quien las lee.
 */
@Getter
@AllArgsConstructor
public class Post {

    public static final int MAX_PHOTOS = 20;
    public static final int MAX_TITLE_LENGTH = 100; // post.title es VARCHAR(100)
    public static final int MAX_DESCRIPTION_LENGTH = 2200; // post.description es VARCHAR(2200)
    public static final int MAX_PLACE_LENGTH = 150; // post.place_name es VARCHAR(150)

    private static final BigDecimal MAX_LAT = BigDecimal.valueOf(90);
    private static final BigDecimal MAX_LON = BigDecimal.valueOf(180);

    private UUID id; // lo genera la BD; null hasta guardar
    private UUID authorId;
    private UUID eventId;
    private String title;
    @Nullable
    private String description;
    private String placeName;
    private BigDecimal lat;
    private BigDecimal lon;
    private List<UUID> photoIds; // en el orden en que se enseñan
    private UUID coverPhotoId;
    private Instant createdAt; // null hasta guardar
    private Instant updatedAt;

    public static Post create(UUID authorId, UUID eventId, String title, @Nullable
    String description, String placeName, BigDecimal lat, BigDecimal lon, List<UUID> photoIds, UUID coverPhotoId) {
        var post = new Post(null, authorId, eventId, cleanTitle(title), cleanDescription(description),
                cleanPlace(placeName), null, null,
                checkPhotos(photoIds), null, null, null);
        post.setLocation(lat, lon);
        post.setCover(coverPhotoId);
        return post;
    }

    /**
     * Cambia lo que no viene a null. Una descripción vacía la quita. lat y lon van juntos. Si cambian las fotos, la
     * portada tiene que seguir en ellas.
     */
    public void update(String title, @Nullable
    String description, String placeName, BigDecimal lat, BigDecimal lon, List<UUID> photoIds,
            UUID coverPhotoId) {
        if (title != null) {
            this.title = cleanTitle(title);
        }
        if (description != null) {
            this.description = cleanDescription(description);
        }
        if (placeName != null) {
            this.placeName = cleanPlace(placeName);
        }
        if (lat != null || lon != null) {
            setLocation(lat, lon);
        }
        // Sin photoIds se revalidan las que quedan: si se borraron todas del álbum, hay que mandar otras
        this.photoIds = checkPhotos(photoIds != null ? photoIds : this.photoIds);
        setCover(coverPhotoId != null ? coverPhotoId : this.coverPhotoId);
    }

    /**
     * Quita las fotos que ya no siguen en el álbum (el borrado allí es lógico y no toca post_photo), manteniendo el
     * orden. Si se fue la portada, pasa a serlo la primera que quede: la misma que ya enseñaba la respuesta. Se llama
     * antes de {@link #update}, para que lo que se guarda coincida con lo que se ve y no se pueda elegir de portada una
     * foto borrada.
     */
    public void retainPhotos(Collection<UUID> visiblePhotoIds) {
        this.photoIds = photoIds.stream().filter(visiblePhotoIds::contains).toList();
        if (!photoIds.contains(coverPhotoId)) {
            this.coverPhotoId = photoIds.isEmpty() ? null : photoIds.getFirst();
        }
    }

    /** Editar y borrar es solo del autor. */
    public void checkAuthor(UUID userId) {
        if (!authorId.equals(userId)) {
            throw new NotPostAuthorException();
        }
    }

    private void setLocation(BigDecimal lat, BigDecimal lon) {
        if (lat == null || lon == null) {
            throw new InvalidPostDataException("lat", "lat y lon tienen que venir juntos");
        }
        if (lat.abs().compareTo(MAX_LAT) > 0) {
            throw new InvalidPostDataException("lat", "Latitud no válida");
        }
        if (lon.abs().compareTo(MAX_LON) > 0) {
            throw new InvalidPostDataException("lon", "Longitud no válida");
        }
        this.lat = lat;
        this.lon = lon;
    }

    private void setCover(UUID coverPhotoId) {
        if (coverPhotoId == null || !photoIds.contains(coverPhotoId)) {
            throw new InvalidPostDataException("coverPhotoId", "La portada tiene que ser una de las fotos");
        }
        this.coverPhotoId = coverPhotoId;
    }

    private static String cleanTitle(String title) {
        return cleanText(title, "title", "El título", MAX_TITLE_LENGTH);
    }

    /** Conserva los saltos de línea de dentro. Vacía es lo mismo que no tener. */
    private static @Nullable String cleanDescription(@Nullable
    String description) {
        String stripped = description == null ? "" : description.strip();
        if (stripped.length() > MAX_DESCRIPTION_LENGTH) {
            throw new InvalidPostDataException("description",
                    "La descripción admite como mucho " + MAX_DESCRIPTION_LENGTH + " caracteres");
        }
        return stripped.isEmpty() ? null : stripped;
    }

    private static String cleanPlace(String placeName) {
        return cleanText(placeName, "placeName", "El lugar", MAX_PLACE_LENGTH);
    }

    private static String cleanText(String value, String field, String label, int maxLength) {
        String stripped = value == null ? "" : value.strip();
        if (stripped.isEmpty()) {
            throw new InvalidPostDataException(field, label + " no puede estar vacío");
        }
        if (stripped.length() > maxLength) {
            throw new InvalidPostDataException(field, label + " admite como mucho " + maxLength + " caracteres");
        }
        return stripped;
    }

    private static List<UUID> checkPhotos(List<UUID> photoIds) {
        if (photoIds == null || photoIds.isEmpty()) {
            throw new InvalidPostDataException("photoIds", "Elige al menos una foto");
        }
        if (photoIds.size() > MAX_PHOTOS) {
            throw new InvalidPostDataException("photoIds", "Como mucho " + MAX_PHOTOS + " fotos");
        }
        // anyMatch y no contains(null): List.of(...).contains(null) lanza NullPointerException
        if (photoIds.stream().anyMatch(Objects::isNull) || new HashSet<>(photoIds).size() != photoIds.size()) {
            throw new InvalidPostDataException("photoIds", "Hay fotos repetidas o vacías");
        }
        return List.copyOf(photoIds);
    }
}
