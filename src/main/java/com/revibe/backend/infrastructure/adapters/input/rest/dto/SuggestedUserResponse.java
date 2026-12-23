package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.discovery.SuggestedUserView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Locale;

/** Alguien a quien podrías seguir. */
public record SuggestedUserResponse(UserCardResponse user,
        @Schema(description = "Por qué sale: follows_you, mutual_follows, shared_plans o popular")
        String reason,
        @Schema(description = "Cuántas personas que sigues le siguen")
        long mutualCount,
        @Schema(description = "Hasta 2 de ellas, para \"Le siguen Ana y 3 más\"")
        List<UserCardResponse> mutualUsers,
        @Schema(description = "Planes en los que habéis estado los dos")
        long sharedPlanCount,
        @Schema(description = "El último de ellos, para \"Fuisteis a ...\"; null si ninguno")
        String sharedPlanTitle) {

    public static SuggestedUserResponse from(SuggestedUserView view) {
        return new SuggestedUserResponse(UserCardResponse.from(view.user()),
                view.reason().name().toLowerCase(Locale.ROOT), view.mutualCount(),
                view.mutualUsers().stream().map(UserCardResponse::from).toList(), view.sharedPlanCount(),
                view.sharedPlanTitle());
    }
}
