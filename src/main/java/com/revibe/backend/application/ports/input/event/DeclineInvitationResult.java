package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.UUID;

/** Resultado de rechazar una invitación: la fila queda en DECLINED. */
public record DeclineInvitationResult(UUID eventId, UUID userId, ParticipantStatus status) {
}
