package com.revibe.backend.application.ports.input.user;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Cambios del perfil. Un campo null no se toca; lastName y bio vacíos se quitan.
 */
public record UpdateProfileCommand(UUID userId, @Nullable
String firstName, @Nullable
String lastName,
        @Nullable
        String bio, @Nullable
        String username) {
}
