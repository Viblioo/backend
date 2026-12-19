package com.revibe.backend.domain.model;

import com.revibe.backend.domain.exception.AlreadyParticipantException;
import com.revibe.backend.domain.exception.EventNotJoinableException;
import com.revibe.backend.domain.exception.NoPendingInvitationException;
import com.revibe.backend.domain.exception.NotParticipantException;
import com.revibe.backend.domain.exception.OwnerCannotLeaveException;
import com.revibe.backend.domain.exception.ParticipantNotFoundException;
import com.revibe.backend.domain.exception.ParticipantNotRemovableException;
import com.revibe.backend.domain.exception.RoleChangeNotAllowedException;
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
    private ParticipantStatus status; // 'invited' | 'requested' | 'accepted' | 'declined' | 'left' | 'removed'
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

    /**
     * Aceptar una invitación o volver tras irse/rechazar (un expulsado no puede). La PK es (event_id, user_id): se
     * reactiva la misma fila.
     */
    public void join(Instant now) {
        if (status == ParticipantStatus.ACCEPTED || status == ParticipantStatus.REQUESTED) {
            throw new AlreadyParticipantException();
        }
        if (isRemoved()) {
            throw EventNotJoinableException.removed();
        }
        this.status = ParticipantStatus.ACCEPTED;
        this.updatedAt = now;
    }

    /**
     * Salir del evento. El owner no puede: antes tendría que cancelarlo o pasar la propiedad. Un admin pierde el rol:
     * si vuelve, es como miembro.
     */
    public void leave(Instant now) {
        if (role == ParticipantRole.OWNER) {
            throw new OwnerCannotLeaveException();
        }
        if (status != ParticipantStatus.ACCEPTED && status != ParticipantStatus.REQUESTED) {
            throw new NotParticipantException();
        }
        this.status = ParticipantStatus.LEFT;
        this.role = ParticipantRole.MEMBER;
        this.updatedAt = now;
    }

    /**
     * Volver a invitar a quien rechazó, se fue o fue expulsado (esto último solo un organizador: lo comprueba el
     * servicio). Se reutiliza la misma fila. Desde INVITED no se llama (el servicio lo trata antes como "ya invitado").
     */
    public void reinvite(UUID invitedBy, Instant now) {
        if (status != ParticipantStatus.DECLINED && status != ParticipantStatus.LEFT && !isRemoved()) {
            throw new AlreadyParticipantException();
        }
        this.status = ParticipantStatus.INVITED;
        this.invitedBy = invitedBy;
        this.updatedAt = now;
    }

    /** El invitado dice que no. Solo con una invitación pendiente. */
    public void decline(Instant now) {
        if (status != ParticipantStatus.INVITED) {
            throw new NoPendingInvitationException();
        }
        this.status = ParticipantStatus.DECLINED;
        this.updatedAt = now;
    }

    /**
     * Expulsar a un aceptado o cancelar una invitación. Solo un organizador aceptado; nadie quita al owner ni a sí
     * mismo (para eso está leave); a un admin solo lo quita el owner. El expulsado queda en REMOVED y pierde el rol de
     * admin; la invitación cancelada, en LEFT.
     */
    public void removeBy(EventParticipant actor, Instant now) {
        if (!actor.isOrganizer() || !actor.isAccepted()) {
            throw ParticipantNotRemovableException.notOrganizer();
        }
        if (this.role == ParticipantRole.OWNER) {
            throw ParticipantNotRemovableException.owner();
        }
        if (this.userId.equals(actor.getUserId())) {
            throw ParticipantNotRemovableException.self();
        }
        if (this.role == ParticipantRole.ADMIN && actor.getRole() != ParticipantRole.OWNER) {
            throw ParticipantNotRemovableException.adminByAdmin();
        }
        if (status != ParticipantStatus.ACCEPTED && status != ParticipantStatus.INVITED) {
            throw new NotParticipantException();
        }
        this.status = isAccepted() ? ParticipantStatus.REMOVED : ParticipantStatus.LEFT;
        this.role = ParticipantRole.MEMBER;
        this.updatedAt = now;
    }

    /**
     * Dar o quitar el rol de admin. Lo da el owner o un admin; lo quita solo el owner. El rol del owner no cambia y
     * nadie más puede serlo. Devuelve si ha cambiado algo: pedir el rol que ya tiene no es un error.
     */
    public boolean changeRoleBy(EventParticipant actor, ParticipantRole newRole, Instant now) {
        if (newRole == ParticipantRole.OWNER) {
            throw new IllegalArgumentException("El owner es siempre quien crea el evento");
        }
        if (!actor.isOrganizer() || !actor.isAccepted()) {
            throw RoleChangeNotAllowedException.notOrganizer();
        }
        if (newRole == ParticipantRole.MEMBER && actor.getRole() != ParticipantRole.OWNER) {
            throw RoleChangeNotAllowedException.onlyOwnerDemotes();
        }
        if (this.role == ParticipantRole.OWNER) {
            throw RoleChangeNotAllowedException.owner();
        }
        if (!isAccepted()) {
            throw new ParticipantNotFoundException();
        }
        if (this.role == newRole) {
            return false;
        }
        this.role = newRole;
        this.updatedAt = now;
        return true;
    }

    public boolean isAccepted() {
        return status == ParticipantStatus.ACCEPTED;
    }

    public boolean isInvited() {
        return status == ParticipantStatus.INVITED;
    }

    public boolean isRequested() {
        return status == ParticipantStatus.REQUESTED;
    }

    public boolean isRemoved() {
        return status == ParticipantStatus.REMOVED;
    }

    public boolean isOrganizer() {
        return role == ParticipantRole.OWNER || role == ParticipantRole.ADMIN;
    }
}
