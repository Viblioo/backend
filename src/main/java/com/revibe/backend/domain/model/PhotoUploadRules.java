package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.AlbumLimitExceededException;
import com.revibe.backend.domain.exception.InvalidPhotoException;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Reglas de subida del álbum (fotos y vídeos). Los valores vienen de la configuración (revibe.album); aquí solo las
 * reglas. No hay límite de fotos ni de vídeos por álbum ni por persona: solo de subidas a medias a la vez.
 *
 * @param allowedContentTypes
 *            tipos MIME aceptados, en minúsculas; image/* son fotos y video/* vídeos. Cada uno necesita extensión en
 *            EXTENSIONS
 * @param maxPhotoBytes
 *            tamaño máximo de una foto
 * @param maxVideoBytes
 *            tamaño máximo de un vídeo
 * @param maxVideoDuration
 *            duración máxima de un vídeo
 * @param maxPendingPerUser
 *            subidas sin confirmar que puede tener a la vez una persona en un álbum
 * @param maxPerRequest
 *            URLs que se pueden pedir de una vez
 * @param captureMaxAge
 *            cuánto puede haber pasado desde que se hizo la foto o el vídeo hasta que se pide subirlo
 */
public record PhotoUploadRules(Set<String> allowedContentTypes, long maxPhotoBytes, long maxVideoBytes,
        Duration maxVideoDuration, int maxPendingPerUser, int maxPerRequest, Duration captureMaxAge) {

    /** Margen sobre la duración máxima al leerla del fichero: el contenedor puede durar unos ms más que lo grabado. */
    public static final Duration VIDEO_DURATION_TOLERANCE = Duration.ofSeconds(1);

    /** Margen por si el reloj del móvil va algo adelantado respecto al del servidor. */
    public static final Duration CLOCK_SKEW = Duration.ofMinutes(1);

    /** La portada de un vídeo es un fotograma: con 2 MB sobra. */
    public static final long MAX_POSTER_BYTES = 2L * 1024 * 1024;

    private static final Set<String> POSTER_TYPES = Set.of("image/jpeg", "image/webp");

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "image/heic", "heic",
            "video/mp4", "mp4");

    public PhotoUploadRules {
        allowedContentTypes = Set.copyOf(allowedContentTypes);
        for (String type : allowedContentTypes) {
            if (!EXTENSIONS.containsKey(type)) {
                throw new IllegalArgumentException("Tipo de fichero sin extensión conocida: " + type);
            }
        }
    }

    /**
     * Comprueba tipo, tamaño y, si es un vídeo, duración y portada. Devuelve el tipo normalizado (minúsculas, sin
     * parámetros) o lanza InvalidPhotoException.
     */
    public String validate(MediaUpload upload) {
        String type = normalize(upload.contentType());
        if (type == null || !allowedContentTypes.contains(type)) {
            throw new InvalidPhotoException("contentType", "Solo se admiten fotos JPEG, PNG, WebP o HEIC y vídeos MP4");
        }
        if (upload.sizeBytes() < 1) {
            throw new InvalidPhotoException("sizeBytes", "El fichero está vacío");
        }
        if (mediaTypeOf(type) == MediaType.PHOTO) {
            if (upload.sizeBytes() > maxPhotoBytes) {
                throw new InvalidPhotoException("sizeBytes",
                        "La foto ocupa más de " + megabytes(maxPhotoBytes) + " MB");
            }
            return type;
        }
        if (upload.sizeBytes() > maxVideoBytes) {
            throw new InvalidPhotoException("sizeBytes", "El vídeo ocupa más de " + megabytes(maxVideoBytes) + " MB");
        }
        Integer durationMs = upload.durationMs();
        if (durationMs == null || durationMs < 1 || durationMs > maxVideoDuration.toMillis()) {
            throw new InvalidPhotoException("durationMs",
                    "El vídeo tiene que durar como mucho " + maxVideoDuration.toSeconds() + " segundos");
        }
        validatePoster(upload.posterContentType(), upload.posterSizeBytes());
        return type;
    }

    /** Tipo normalizado de la portada de un vídeo, o InvalidPhotoException. */
    public String validatePoster(@Nullable
    String contentType, @Nullable
    Long sizeBytes) {
        String type = normalize(contentType);
        if (type == null || !POSTER_TYPES.contains(type)) {
            throw new InvalidPhotoException("poster.contentType", "La portada del vídeo tiene que ser JPEG o WebP");
        }
        if (sizeBytes == null || sizeBytes < 1 || sizeBytes > MAX_POSTER_BYTES) {
            throw new InvalidPhotoException("poster.sizeBytes",
                    "La portada del vídeo ocupa más de " + megabytes(MAX_POSTER_BYTES) + " MB o está vacía");
        }
        return type;
    }

    /**
     * Solo cosas hechas con la cámara de la app durante el plan: ni fotos de la galería ni de antes de empezar. La hora
     * la pone la app, así que esto frena a la app normal; el freno de verdad es que la app no ofrece la galería.
     */
    public void checkCapturedAt(@Nullable
    Instant capturedAt, Instant startsAt, Instant endsAt, Instant now) {
        if (capturedAt == null) {
            throw new InvalidPhotoException("capturedAt", "Falta cuándo se hizo la foto o el vídeo");
        }
        if (capturedAt.isAfter(now.plus(CLOCK_SKEW))) {
            throw new InvalidPhotoException("capturedAt", "La hora de la foto o el vídeo está en el futuro");
        }
        if (capturedAt.isBefore(startsAt) || capturedAt.isAfter(endsAt)) {
            throw new InvalidPhotoException("capturedAt", "Solo se pueden subir fotos y vídeos hechos durante el plan");
        }
        if (capturedAt.isBefore(now.minus(captureMaxAge).minus(CLOCK_SKEW))) {
            throw new InvalidPhotoException("capturedAt",
                    "Solo se pueden subir fotos y vídeos recién hechos con la cámara de ReVibe");
        }
    }

    /** La duración leída del fichero cabe en el máximo (con el margen del contenedor). */
    public boolean acceptsVideoDuration(long durationMs) {
        return durationMs > 0 && durationMs <= maxVideoDuration.plus(VIDEO_DURATION_TOLERANCE).toMillis();
    }

    public void checkBatchSize(int files) {
        if (files < 1 || files > maxPerRequest) {
            throw new InvalidPhotoException("files",
                    "Puedes subir entre 1 y " + maxPerRequest + " fotos o vídeos a la vez");
        }
    }

    /**
     * @param pendingByUser
     *            subidas sin confirmar de esta persona en el álbum
     * @param requested
     *            cuántas pide ahora
     */
    public void checkPending(int pendingByUser, int requested) {
        if (pendingByUser + requested > maxPendingPerUser) {
            throw AlbumLimitExceededException.tooManyPending(maxPendingPerUser);
        }
    }

    public String extensionFor(String contentType) {
        return EXTENSIONS.get(contentType);
    }

    public static MediaType mediaTypeOf(String contentType) {
        return contentType.startsWith("video/") ? MediaType.VIDEO : MediaType.PHOTO;
    }

    /** "image/JPEG; charset=x" → "image/jpeg". Null si viene vacío. */
    public static @Nullable String normalize(@Nullable
    String contentType) {
        if (contentType == null) {
            return null;
        }
        String type = contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        return type.isEmpty() ? null : type;
    }

    private static long megabytes(long bytes) {
        return bytes / (1024 * 1024);
    }
}
