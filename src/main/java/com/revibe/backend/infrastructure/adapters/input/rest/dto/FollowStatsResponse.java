package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.social.FollowStats;
import io.swagger.v3.oas.annotations.media.Schema;

public record FollowStatsResponse(
        @Schema(description = "Cuántos le siguen", example = "120")
        long followers,
        @Schema(description = "A cuántos sigue", example = "87")
        long following) {

    public static FollowStatsResponse from(FollowStats stats) {
        return new FollowStatsResponse(stats.followers(), stats.following());
    }
}
