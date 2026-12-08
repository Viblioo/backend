package com.revibe.backend.application.ports.input.album;

import java.util.UUID;

public record DeletePhotoCommand(UUID eventId, UUID photoId, UUID userId) {
}
