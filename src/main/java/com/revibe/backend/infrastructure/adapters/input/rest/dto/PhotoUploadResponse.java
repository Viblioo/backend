package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.album.PhotoUploadTicket;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Dónde subir una foto: la app hace un PUT a uploadUrl con estas cabeceras y luego confirma con photoId. */
public record PhotoUploadResponse(
        UUID photoId,
        @Schema(description = "URL firmada al almacén (no al backend). Caduca en expiresAt")
        String uploadUrl,
        @Schema(example = "PUT")
        String method,
        @Schema(description = "Cabeceras que hay que mandar tal cual: forman parte de la firma")
        Map<String, String> headers,
        Instant expiresAt) {

    public static PhotoUploadResponse from(PhotoUploadTicket ticket) {
        return new PhotoUploadResponse(ticket.photoId(), ticket.upload().url(), ticket.upload().method(),
                ticket.upload().headers(), ticket.upload().expiresAt());
    }

    // La URL firmada es una credencial temporal
    @Override
    public String toString() {
        return "PhotoUploadResponse[photoId=%s]".formatted(photoId);
    }
}
