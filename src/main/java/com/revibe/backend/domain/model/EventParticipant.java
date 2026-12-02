package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.AlreadyParticipantException;
import com.revibe.backend.domain.exception.NotParticipantException;
import com.revibe.backend.domain.exception.OwnerCannotLeaveException;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EventParticipant {

    private UUID eventId;
    private UUID userId;
    private ParticipantRole role; // 'owner' | 'admin' | 'member'
    private ParticipantStatus status; // 'invited' | 'requested' | 'accepted' | 'declined' | 'left'
    private UUID invitedBy; // null si entró por su cuenta
    private UUID lastReadMessageId; // último mensaje leído del chat; null si no ha leído ninguno
    private Instant chatMutedUntil; // chat silenciado hasta esa fecha; null si no
    private Instant createdAt;
    private Instant updatedAt;

    /** El creador del evento: owner y aceptado desde el principio. */
    public static EventParticipant owner(UUID eventId, UUID userId) {
        return new EventParticipant(eventId, userId, ParticipantRole.OWNER, ParticipantStatus.ACCEPTED, null, null,
                null, null, null);
    }

    /** Alguien que se une por su cuenta a un evento abierto (público o de amigos). */
    public static EventParticipant joined(UUID eventId, UUID userId) {
        return new EventParticipant(eventId, userId, ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED, null, null,
                null, null, null);
    }

    /** Invitado por otro participante; todavía no ha aceptado. */
    public static EventParticipant invited(UUID eventId, UUID userId, UUID invitedBy) {
        return new EventParticipant(eventId, userId, ParticipantRole.MEMBER, ParticipantStatus.INVITED, invitedBy,
                null, null, null, null);
    }

    /** Aceptar una invitación o volver tras irse/rechazar. La PK es (event_id, user_id): se reactiva la misma fila. */
    public void join(Instant now) {
        if (status == ParticipantStatus.ACCEPTED || status == ParticipantStatus.REQUESTED) {
            throw new AlreadyParticipantException();
        }
        this.status = ParticipantStatus.ACCEPTED;
        this.updatedAt = now;
    }

    /** Salir del evento. El owner no puede: antes tendría que cancelarlo o pasar la propiedad. */
    public void leave(Instant now) {
        if (role == ParticipantRole.OWNER) {
            throw new OwnerCannotLeaveException();
        }
        if (status != ParticipantStatus.ACCEPTED && status != ParticipantStatus.REQUESTED) {
            throw new NotParticipantException();
        }
        this.status = ParticipantStatus.LEFT;
        this.updatedAt = now;
    }

    public boolean isAccepted() {
        return status == ParticipantStatus.ACCEPTED;
    }

    public boolean isInvited() {
        return status == ParticipantStatus.INVITED;
    }

    public boolean isOrganizer() {
        return role == ParticipantRole.OWNER || role == ParticipantRole.ADMIN;
    }
}
