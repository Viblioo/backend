package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;

/** Dónde subir una imagen: la app hace un PUT a uploadUrl con estas cabeceras y luego confirma con key. */
public record MediaUploadResponse(
        @Schema(description = "Key que hay que mandar al confirmar")
        String key,
        @Schema(description = "URL firmada al almacén (no al backend). Caduca en expiresAt")
        String uploadUrl,
        @Schema(example = "PUT")
        String method,
        @Schema(description = "Cabeceras que hay que mandar tal cual: forman parte de la firma")
        Map<String, String> headers,
        Instant expiresAt) {

    public static MediaUploadResponse of(String key, PresignedUpload upload) {
        return new MediaUploadResponse(key, upload.url(), upload.method(), upload.headers(), upload.expiresAt());
    }

    // La URL firmada es una credencial temporal
    @Override
    public String toString() {
        return "MediaUploadResponse[key=%s]".formatted(key);
    }
}
