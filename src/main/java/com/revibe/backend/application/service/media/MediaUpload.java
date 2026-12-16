package com.revibe.backend.application.service.media;

import com.revibe.backend.application.ports.output.storage.PresignedUpload;

/** Key generada por el servidor y la URL firmada para subir a ella. */
public record MediaUpload(String key, PresignedUpload upload) {
}
