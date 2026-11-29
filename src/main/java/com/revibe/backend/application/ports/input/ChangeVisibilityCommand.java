package com.revibe.backend.application.ports.input;

import java.util.UUID;

public record ChangeVisibilityCommand(UUID userId, boolean isPrivate) {
}
