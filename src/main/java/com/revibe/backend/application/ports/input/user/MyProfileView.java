package com.revibe.backend.application.ports.input.user;

import com.revibe.backend.domain.model.User;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * El usuario de la sesión con todo lo que puede editar.
 *
 * @param avatarUrl
 *            URL para descargar su avatar; null si no tiene
 * @param nextUsernameChangeAt
 *            desde cuándo puede volver a cambiar el username; null si ya puede
 * @param isModerator
 *            si puede ver y resolver denuncias
 */
public record MyProfileView(User user, @Nullable
String avatarUrl, @Nullable
Instant nextUsernameChangeAt, boolean isModerator) {
}
