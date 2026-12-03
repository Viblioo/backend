package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.UUID;

public record ListParticipantQuery(UUID eventId, UUID viewerId, ParticipantStatus status) {
}
