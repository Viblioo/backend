package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.AlbumLimitExceededException;
import com.revibe.backend.domain.exception.InvalidPhotoException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Límites de subida del álbum. Los valores vienen de la configuración (revibe.album); aquí solo las reglas.
 *
 * @param allowedContentTypes
 *            tipos MIME aceptados, en minúsculas; cada uno necesita extensión en EXTENSIONS
 * @param maxPhotoBytes
 *            tamaño máximo de una foto
 * @param maxPendingPerUser
 *            subidas sin confirmar que puede tener a la vez una persona en un álbum
 * @param maxPhotosPerEvent
 *            fotos (pendientes + listas) que caben en un álbum
 * @param maxPerRequest
 *            URLs que se pueden pedir de una vez
 */
public record PhotoUploadRules(Set<String> allowedContentTypes, long maxPhotoBytes, int maxPendingPerUser,
        int maxPhotosPerEvent, int maxPerRequest) {

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "image/heic", "heic");

    public PhotoUploadRules {
        allowedContentTypes = Set.copyOf(allowedContentTypes);
        for (String type : allowedContentTypes) {
            if (!EXTENSIONS.containsKey(type)) {
                throw new IllegalArgumentException("Tipo de foto sin extensión conocida: " + type);
            }
        }
    }

    /** Devuelve el tipo normalizado (minúsculas, sin parámetros) o lanza InvalidPhotoException. */
    public String validate(String contentType, long sizeBytes) {
        String type = normalize(contentType);
        if (type == null || !allowedContentTypes.contains(type)) {
            throw new InvalidPhotoException("contentType", "Solo se admiten fotos JPEG, PNG, WebP o HEIC");
        }
        if (sizeBytes < 1) {
            throw new InvalidPhotoException("sizeBytes", "La foto está vacía");
        }
        if (sizeBytes > maxPhotoBytes) {
            throw new InvalidPhotoException("sizeBytes",
                    "La foto ocupa más de " + maxPhotoBytes / (1024 * 1024) + " MB");
        }
        return type;
    }

    public void checkBatchSize(int files) {
        if (files < 1 || files > maxPerRequest) {
            throw new InvalidPhotoException("files", "Puedes subir entre 1 y " + maxPerRequest + " fotos a la vez");
        }
    }

    /**
     * @param pendingByUser
     *            subidas sin confirmar de esta persona en el álbum
     * @param activeInAlbum
     *            fotos pendientes + listas del álbum
     * @param requested
     *            cuántas pide ahora
     */
    public void checkLimits(int pendingByUser, int activeInAlbum, int requested) {
        if (pendingByUser + requested > maxPendingPerUser) {
            throw AlbumLimitExceededException.tooManyPending(maxPendingPerUser);
        }
        if (activeInAlbum + requested > maxPhotosPerEvent) {
            throw AlbumLimitExceededException.albumFull(maxPhotosPerEvent);
        }
    }

    public String extensionFor(String contentType) {
        return EXTENSIONS.get(contentType);
    }

    /** "image/JPEG; charset=x" → "image/jpeg". Null si viene vacío. */
    public static String normalize(String contentType) {
        if (contentType == null) {
            return null;
        }
        String type = contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        return type.isEmpty() ? null : type;
    }
}
