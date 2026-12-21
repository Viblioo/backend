package com.revibe.backend.application.ports.input.social;

import java.util.UUID;

/** {@code userId} (el del token) hace algo sobre {@code targetId}: seguir, bloquear, quitar de amigos... */
public record SocialTargetCommand(UUID userId, UUID targetId) {
}
