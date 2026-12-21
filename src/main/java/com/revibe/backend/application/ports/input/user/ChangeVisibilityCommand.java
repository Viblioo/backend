package com.revibe.backend.application.ports.input.user;

import java.util.UUID;

public record ChangeVisibilityCommand(UUID userId, boolean isPrivate) {
}
