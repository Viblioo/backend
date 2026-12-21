package com.revibe.backend.application.ports.input.user;

import com.revibe.backend.application.ports.output.storage.PresignedUpload;

/** Dónde subir la foto de perfil y con qué key confirmarla después. */
public record AvatarUploadTicket(String key, PresignedUpload upload) {
}
