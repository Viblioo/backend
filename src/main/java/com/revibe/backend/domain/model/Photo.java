package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.InvalidPhotoException;
import com.revibe.backend.domain.exception.PhotoDeleteNotAllowedException;
import com.revibe.backend.domain.exception.PhotoNotFoundException;
import com.revibe.backend.domain.exception.PhotoUploadExpiredException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Una foto del álbum secreto (tabla photo). Nace PROCESSING cuando la app pide la URL de subida, pasa a READY al
 * confirmar (después de que el servidor compruebe el fichero) y puede acabar REJECTED o DELETED. La key la genera el
 * servidor: el cliente nunca elige dónde se guarda.
 */
@Getter
@AllArgsConstructor
public class Photo {

    /** Lado máximo que aceptamos en width/height: protege de valores absurdos, la app manda como mucho 2048. */
    public static final int MAX_DIMENSION = 20_000;

    private UUID id; // lo genera el servidor antes de guardar: va dentro de la key
    private UUID albumId;
    private UUID uploaderId;
    private String storageKey;
    private String contentType;
    private long sizeBytes; // el declarado al pedir la URL; la subida firmada obliga a que coincida
    private Integer width; // null hasta confirmar
    private Integer height;
    private String blurHash; // null hasta confirmar
    private PhotoStatus status;
    private int likeCount;
    private int commentCount;
    private Instant createdAt; // cuándo se pidió la URL
    private Instant uploadedAt; // cuándo se confirmó; null mientras PROCESSING

    /** Reserva una foto para subir. Valida tipo y tamaño con las reglas del álbum. */
    public static Photo pending(UUID id, UUID eventId, UUID albumId, UUID uploaderId, String contentType,
            long sizeBytes, PhotoUploadRules rules, Instant now) {
        String type = rules.validate(contentType, sizeBytes);
        String key = storageKeyFor(eventId, id, rules.extensionFor(type));
        return new Photo(id, albumId, uploaderId, key, type, sizeBytes, null, null, null, PhotoStatus.PROCESSING, 0,
                0, now, null);
    }

    /** events/{eventId}/photos/{photoId}.{ext} */
    public static String storageKeyFor(UUID eventId, UUID photoId, String extension) {
        return "events/" + eventId + "/photos/" + photoId + "." + extension;
    }

    /**
     * Solo quien pidió la subida la confirma, mientras siga PROCESSING y antes de que caduque. La caducidad deja margen
     * a quien pidió la URL justo antes de endsAt: confirma aunque el álbum ya esté revelado.
     */
    public void checkConfirmable(UUID userId, Instant now, Duration pendingTtl) {
        if (!uploaderId.equals(userId) || status != PhotoStatus.PROCESSING) {
            throw new PhotoNotFoundException();
        }
        if (now.isAfter(createdAt.plus(pendingTtl))) {
            throw new PhotoUploadExpiredException();
        }
    }

    /** Lo que hay en el almacén coincide con lo que se pidió: mismo tamaño y mismo tipo. */
    public boolean matchesStoredObject(long storedSizeBytes, String storedContentType) {
        return storedSizeBytes == sizeBytes
                && Objects.equals(PhotoUploadRules.normalize(storedContentType), contentType);
    }

    /** La foto ya está en el almacén y es correcta: entra en la galería. */
    public void confirm(int width, int height, String blurHash, Instant now) {
        if (status != PhotoStatus.PROCESSING) {
            throw new PhotoNotFoundException();
        }
        if (width < 1 || width > MAX_DIMENSION) {
            throw new InvalidPhotoException("width", "Ancho de la foto no válido");
        }
        if (height < 1 || height > MAX_DIMENSION) {
            throw new InvalidPhotoException("height", "Alto de la foto no válido");
        }
        if (!BlurHash.isValid(blurHash)) {
            throw new InvalidPhotoException("blurHash", "La vista borrosa de la foto no es válida");
        }
        this.width = width;
        this.height = height;
        this.blurHash = blurHash;
        this.status = PhotoStatus.READY;
        this.uploadedAt = now;
    }

    /** Lo subido no coincide: queda fuera y el servicio borra el objeto. */
    public void reject() {
        if (status != PhotoStatus.PROCESSING) {
            throw new PhotoNotFoundException();
        }
        this.status = PhotoStatus.REJECTED;
    }

    /** Borrado lógico. Puede quien la subió o un organizador del evento. */
    public void deleteBy(UUID actorId, boolean actorIsOrganizer) {
        if (status != PhotoStatus.READY && status != PhotoStatus.PROCESSING) {
            throw new PhotoNotFoundException();
        }
        if (!uploaderId.equals(actorId) && !actorIsOrganizer) {
            throw new PhotoDeleteNotAllowedException();
        }
        this.status = PhotoStatus.DELETED;
    }

    /** La quita un moderador de la app, aunque no esté en el plan. Solo se denuncian fotos de la galería. */
    public void deleteByModerator() {
        if (!isVisibleInGallery()) {
            throw new PhotoNotFoundException();
        }
        this.status = PhotoStatus.DELETED;
    }

    /** Sale en la galería (borrosa o nítida según la fase). */
    public boolean isVisibleInGallery() {
        return status == PhotoStatus.READY;
    }

    /**
     * Se puede entregar la URL de la foto real. Hasta endsAt nadie la recibe, ni quien la subió: la galería solo tiene
     * el blurHash, así que ni siquiera una app modificada puede verla antes.
     */
    public boolean canShowOriginal(AlbumPhase phase) {
        return isVisibleInGallery() && phase.showsOriginals();
    }

    public boolean isPending() {
        return status == PhotoStatus.PROCESSING;
    }

    /** Una subida sin confirmar que ya no se va a confirmar: la limpia el job. */
    public boolean isAbandoned(Instant now, Duration pendingTtl) {
        return isPending() && now.isAfter(createdAt.plus(pendingTtl));
    }
}
