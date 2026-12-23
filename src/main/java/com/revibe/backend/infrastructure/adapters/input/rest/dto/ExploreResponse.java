package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.discovery.ExplorePage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Una página de Explorar. */
public record ExploreResponse(List<PostResponse> posts,
        @Schema(description = "Para la página siguiente (?offset=...). null si no hay más") @Nullable
        Integer nextOffset) {

    public static ExploreResponse from(ExplorePage page) {
        return new ExploreResponse(page.posts().stream().map(PostResponse::from).toList(), page.nextOffset());
    }
}
