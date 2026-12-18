package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.ParticipantRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.Locale;

/** Body de PUT /api/v1/events/{eventId}/participants/{userId}/role. */
public record ChangeParticipantRoleRequest(
        @Schema(example = "admin", description = "admin o member") @NotNull(message = "Indica el rol") @Pattern(regexp = "admin|member", message = "Rol no válido: usa admin o member")
        String role) {

    public ParticipantRole toRole() {
        return ParticipantRole.valueOf(role.toUpperCase(Locale.ROOT));
    }
}
