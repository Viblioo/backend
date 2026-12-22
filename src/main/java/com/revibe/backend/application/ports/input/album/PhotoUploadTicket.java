package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Una subida reservada: el id con el que luego se confirma y la URL firmada a la que mandar los bytes.
 *
 * @param posterUpload
 *            solo vídeos: URL firmada para su portada, que hay que subir antes de confirmar
 */
public record PhotoUploadTicket(UUID photoId, PresignedUpload upload, @Nullable
PresignedUpload posterUpload) {
}
