package com.revibe.backend.application.ports.input.event;

import java.util.UUID;

/** Un usuario que no se ha invitado y por qué. */
public record SkippedInvite(UUID userId, InviteSkipReason reason) {
}
