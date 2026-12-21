package com.revibe.backend.application.ports.input.user;

import com.revibe.backend.application.ports.output.social.Relationship;
import com.revibe.backend.application.ports.output.user.PublicUser;
import org.springframework.lang.Nullable;

/**
 * Perfil de un usuario visto por otro.
 *
 * @param avatarUrl
 *            URL para descargar el avatar; null si no tiene
 * @param relationship
 *            null si es el propio perfil
 */
public record UserProfileView(PublicUser user, @Nullable
String avatarUrl, long followers, long following, @Nullable
Relationship relationship) {
}
