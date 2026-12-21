package com.revibe.backend.application.ports.input.post;

import java.util.UUID;

public record DeletePostCommand(UUID postId, UUID userId) {
}
