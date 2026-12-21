package com.revibe.backend.application.ports.input.social;

import java.util.UUID;

/** {@code receiverId} (el del token, el que recibió la solicitud) acepta o rechaza la solicitud {@code requestId}. */
public record RespondFollowRequestCommand(UUID receiverId, UUID requestId) {
}
