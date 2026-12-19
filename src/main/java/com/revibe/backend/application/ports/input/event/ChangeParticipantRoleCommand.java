package com.revibe.backend.application.ports.input.event;

import com.revibe.backend.domain.model.ParticipantRole;
import java.util.UUID;

/** newRole solo puede ser ADMIN o MEMBER: el owner es siempre quien crea el evento. */
public record ChangeParticipantRoleCommand(UUID eventId, UUID actorId, UUID targetUserId, ParticipantRole newRole) {
}
