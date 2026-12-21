package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.social.FollowOutcome;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Locale;

/** Resultado de pulsar "seguir". */
public record FollowResponse(
        @Schema(description = "following: ya le sigues (cuenta pública). requested: cuenta privada, se ha enviado una "
                + "solicitud.", allowableValues = {
                        "following", "requested"}, example = "following")
        String status){

    public static FollowResponse from(FollowOutcome outcome) {
        return new FollowResponse(outcome.name().toLowerCase(Locale.ROOT));
    }
}
