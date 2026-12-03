package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/** A quién invitar: entre 1 y 20 usuarios. Los repetidos se quitan solos (Set). */
public record InviteParticipantsRequest(
        @NotEmpty(message = "Indica al menos un usuario") @Size(max = 20, message = "Como mucho 20 usuarios a la vez")
        Set<@NotNull UUID> userIds) {
}
