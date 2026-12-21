package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.UUID;

public record LeaveEventResult(UUID eventId, UUID userId, ParticipantStatus status) {

    @Override
    public String toString() {
        return "LeaveEventResult[eventId=%s, userId=%s, status=%s]".formatted(eventId, userId, status);
    }
}
