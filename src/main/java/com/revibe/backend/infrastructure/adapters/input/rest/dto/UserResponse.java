package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.user.MyProfileView;
import com.revibe.backend.domain.model.User;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * El usuario de la sesión con su perfil. Nunca password_hash.
 */
public record UserResponse(UUID id, String username, String email, String firstName, String lastName, String status,
        Instant createdAt,
        @Schema(description = "Biografía; null si no tiene")
        String bio,
        @Schema(description = "URL del avatar; null si no tiene")
        String avatarUrl,
        boolean isPrivate,
        LocalDate birthDate,
        @Schema(description = "Desde cuándo puede volver a cambiar el username; null si ya puede")
        Instant nextUsernameChangeAt,
        @Schema(description = "Si es moderador. Solo viene en las respuestas de /users/me; null en registro y login")
        Boolean isModerator) {

    public static UserResponse from(MyProfileView view) {
        return from(view.user(), view.avatarUrl(), view.nextUsernameChangeAt(), view.isModerator());
    }

    /** Sin URL del avatar ni si es moderador (registro, login): la app lo saca de GET /users/me. */
    public static UserResponse from(User user) {
        return from(user, null, null, null);
    }

    private static UserResponse from(User user, @Nullable
    String avatarUrl, @Nullable
    Instant nextUsernameChangeAt, @Nullable
    Boolean isModerator) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFirstName(),
                user.getLastName(), user.getStatus().name().toLowerCase(Locale.ROOT), user.getCreatedAt(),
                user.getBio(), avatarUrl, user.isPrivate(), user.getBirthDate(), nextUsernameChangeAt,
                isModerator);
    }
}
