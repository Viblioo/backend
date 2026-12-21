package com.revibe.backend.application.ports.input.event;

import java.util.UUID;

/** Rechazar la invitación a un evento: cuál y quién la rechaza. */
public record DeclineInvitationCommand(UUID eventId, UUID userId) {
}
