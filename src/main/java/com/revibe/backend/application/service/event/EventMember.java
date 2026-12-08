package com.revibe.backend.application.service.event;

import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventParticipant;

/** Un participante aceptado junto con su evento. Lo devuelve EventMemberAccess.requireAcceptedMember. */
public record EventMember(Event event, EventParticipant me) {
}
