package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.ParticipantStatus;
import java.util.UUID;

/**
 * Resultado de unirse a un evento.
 * <p>
 * status: ACCEPTED si entra directo (público, amigos, o aceptando una invitación), REQUESTED si en el futuro añadís
 * planes que requieren aprobación.
 */
public record JoinEventResult(UUID eventId, UUID userId, ParticipantStatus status) {
}
