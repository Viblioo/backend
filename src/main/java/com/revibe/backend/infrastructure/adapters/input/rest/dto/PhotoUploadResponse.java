package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.album.PhotoUploadTicket;
import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Dónde subir una foto o un vídeo: la app hace un PUT a uploadUrl con estas cabeceras (y, si es un vídeo, otro PUT de
 * la portada a poster.uploadUrl) y luego confirma con photoId.
 */
public record PhotoUploadResponse(
        UUID photoId,
        @Schema(description = "URL firmada al almacén (no al backend). Caduca en expiresAt")
        String uploadUrl,
        @Schema(example = "PUT")
        String method,
        @Schema(description = "Cabeceras que hay que mandar tal cual: forman parte de la firma")
        Map<String, String> headers,
        Instant expiresAt,
        @Schema(description = "Solo vídeos: dónde subir la portada. null en las fotos")
        Upload poster) {

    public record Upload(String uploadUrl, String method, Map<String, String> headers, Instant expiresAt) {

        static Upload from(PresignedUpload upload) {
            return new Upload(upload.url(), upload.method(), upload.headers(), upload.expiresAt());
        }

        @Override
        public String toString() {
            return "Upload[expiresAt=%s]".formatted(expiresAt);
        }
    }

    public static PhotoUploadResponse from(PhotoUploadTicket ticket) {
        return new PhotoUploadResponse(ticket.photoId(), ticket.upload().url(), ticket.upload().method(),
                ticket.upload().headers(), ticket.upload().expiresAt(),
                ticket.posterUpload() == null ? null : Upload.from(ticket.posterUpload()));
    }

    // La URL firmada es una credencial temporal
    @Override
    public String toString() {
        return "PhotoUploadResponse[photoId=%s]".formatted(photoId);
    }
}
