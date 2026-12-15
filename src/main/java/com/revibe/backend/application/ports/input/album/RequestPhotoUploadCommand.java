package com.revibe.backend.application.ports.input.album;

import java.util.List;
import java.util.UUID;

public record RequestPhotoUploadCommand(UUID eventId, UUID userId, List<PhotoFileSpec> files) {
}
