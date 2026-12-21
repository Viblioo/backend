package com.revibe.backend.infrastructure.adapters.input.rest.dto;

import com.revibe.backend.application.ports.input.moderation.ReportResult;
import java.time.Instant;
import java.util.UUID;

public record ReportResponse(UUID id, Instant createdAt) {

    public static ReportResponse from(ReportResult result) {
        return new ReportResponse(result.id(), result.createdAt());
    }
}
