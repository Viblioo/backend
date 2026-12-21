package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.user.UserCardView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Un usuario en una lista: nombre y avatar. */
public record UserCardResponse(
        UUID id,
        String username,
        String firstName,
        String lastName,
        @Schema(description = "URL del avatar; null si no tiene")
        String avatarUrl,
        boolean isPrivate) {

    public static UserCardResponse from(UserCardView view) {
        var user = view.user();
        return new UserCardResponse(user.id(), user.username(), user.firstName(), user.lastName(), view.avatarUrl(),
                user.isPrivate());
    }
}
