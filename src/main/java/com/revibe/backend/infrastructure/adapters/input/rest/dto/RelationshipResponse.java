package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.output.social.Relationship;
import io.swagger.v3.oas.annotations.media.Schema;

/** La relación vista desde quien hace la petición. */
public record RelationshipResponse(
        @Schema(description = "Le sigues")
        boolean following,
        @Schema(description = "Te sigue")
        boolean followedBy,
        @Schema(description = "Os seguís mutuamente")
        boolean friends,
        @Schema(description = "Le has enviado una solicitud de seguimiento que sigue pendiente")
        boolean requestSent,
        @Schema(description = "Te ha enviado una solicitud de seguimiento que sigue pendiente")
        boolean requestReceived,
        @Schema(description = "Le has bloqueado")
        boolean blocking) {

    public static RelationshipResponse from(Relationship r) {
        return new RelationshipResponse(r.following(), r.followedBy(), r.friends(), r.requestSent(),
                r.requestReceived(), r.blocking());
    }
}
