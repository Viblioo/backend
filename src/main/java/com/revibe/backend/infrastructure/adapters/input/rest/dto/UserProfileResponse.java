package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.user.UserProfileView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String username,
        String firstName,
        String lastName,
        @Schema(description = "URL del avatar; null si no tiene")
        String avatarUrl,
        String bio,
        boolean isPrivate,
        long followers,
        long following,
        @Schema(description = "Tu relación con este usuario; null si es tu propio perfil")
        RelationshipResponse relationship) {

    public static UserProfileResponse from(UserProfileView view) {
        var user = view.user();
        return new UserProfileResponse(user.id(), user.username(), user.firstName(), user.lastName(),
                view.avatarUrl(), user.bio(), user.isPrivate(), view.followers(), view.following(),
                view.relationship() == null ? null : RelationshipResponse.from(view.relationship()));
    }
}
