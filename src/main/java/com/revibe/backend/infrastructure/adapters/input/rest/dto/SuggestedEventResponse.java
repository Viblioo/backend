package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.discovery.SuggestedEventView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Un plan al que te puedes unir. */
public record SuggestedEventResponse(EventResponse event, long participantCount,
        @Schema(description = "Cuántos amigos tuyos van")
        long friendsGoingCount,
        @Schema(description = "Hasta 3 de ellos")
        List<UserCardResponse> friendsGoing,
        @Schema(description = "A cuántos km está, con un decimal; null si no envías lat y lon") @Nullable
        Double distanceKm) {

    public static SuggestedEventResponse from(SuggestedEventView view) {
        var item = view.item();
        return new SuggestedEventResponse(EventResponse.from(item.event(), item.coverUrl()), item.participantCount(),
                view.friendsGoingCount(), view.friendsGoing().stream().map(UserCardResponse::from).toList(),
                view.distanceKm() == null ? null : Math.round(view.distanceKm() * 10) / 10.0);
    }
}
