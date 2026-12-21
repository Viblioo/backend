package com.revibe.backend.application.ports.input.social;

import java.util.UUID;

/** {@code senderId} (el del token, el que envió la solicitud) cancela la solicitud {@code requestId}. */
public record CancelFollowRequestCommand(UUID senderId, UUID requestId) {
}
