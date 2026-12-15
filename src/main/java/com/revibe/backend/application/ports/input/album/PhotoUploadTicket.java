package com.revibe.backend.application.ports.input.album;

import com.revibe.backend.application.ports.output.storage.PresignedUpload;
import java.util.UUID;

/** Una subida reservada: el id con el que luego se confirma y la URL firmada a la que mandar los bytes. */
public record PhotoUploadTicket(UUID photoId, PresignedUpload upload) {
}
