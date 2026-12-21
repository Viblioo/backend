package com.revibe.backend.application.ports.output.user;

import java.util.UUID;
import org.springframework.lang.Nullable;

/** Lo que cualquiera puede ver de otro usuario: sin email, fecha de nacimiento ni nada de la cuenta. */
public record PublicUser(UUID id, String username, String firstName, @Nullable
String lastName, @Nullable
String avatarKey, @Nullable
String bio, boolean isPrivate) {
}
