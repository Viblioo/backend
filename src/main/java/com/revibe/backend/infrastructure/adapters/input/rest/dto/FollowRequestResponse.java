package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.domain.model.FollowRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public record FollowRequestResponse(
        UUID id,
        @Schema(description = "Quien pide seguir")
        UUID senderId,
        @Schema(description = "La cuenta privada que tiene que aceptar")
        UUID receiverId,
        @Schema(allowableValues = {
                "pending", "accepted", "rejected", "cancelled"}, example = "pending")
        String status,
        Instant createdAt,
        @Schema(description = "Cuándo se aceptó, rechazó o canceló; null si sigue pendiente")
        Instant respondedAt){

    public static FollowRequestResponse from(FollowRequest request) {
        return new FollowRequestResponse(request.getId(), request.getSenderId(), request.getReceiverId(),
                request.getStatus().name().toLowerCase(Locale.ROOT), request.getCreatedAt(),
                request.getRespondedAt());
    }
}
