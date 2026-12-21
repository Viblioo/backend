package com.revibe.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.domain.exception.AlreadyParticipantException;
import com.revibe.backend.domain.exception.EventNotJoinableException;
import com.revibe.backend.domain.exception.NoPendingInvitationException;
import com.revibe.backend.domain.exception.NotParticipantException;
import com.revibe.backend.domain.exception.ParticipantNotFoundException;
import com.revibe.backend.domain.exception.ParticipantNotRemovableException;
import com.revibe.backend.domain.exception.RoleChangeNotAllowedException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class EventParticipantTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private final UUID eventId = UUID.randomUUID();

    @ParameterizedTest
    @EnumSource(value = ParticipantStatus.class, names = {"LEFT", "DECLINED", "REMOVED"})
    void reinviteBringsBackSomeoneWhoIsOut(ParticipantStatus status) {
        UUID inviter = UUID.randomUUID();
        var p = participant(ParticipantRole.MEMBER, status);

        p.reinvite(inviter, NOW);

        assertThat(p.getStatus()).isEqualTo(ParticipantStatus.INVITED);
        assertThat(p.getInvitedBy()).isEqualTo(inviter);
        assertThat(p.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void reinviteFailsForSomeoneAlreadyIn() {
        var p = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> p.reinvite(UUID.randomUUID(), NOW)).isInstanceOf(AlreadyParticipantException.class);
    }

    @Test
    void declineOnlyWorksWithAPendingInvitation() {
        var invited = participant(ParticipantRole.MEMBER, ParticipantStatus.INVITED);
        invited.decline(NOW);
        assertThat(invited.getStatus()).isEqualTo(ParticipantStatus.DECLINED);

        var accepted = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);
        assertThatThrownBy(() -> accepted.decline(NOW)).isInstanceOf(NoPendingInvitationException.class);
    }

    @Test
    void ownerRemovesAMemberWhoCannotComeBackAlone() {
        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var target = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        target.removeBy(owner, NOW);

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.REMOVED);
        assertThatThrownBy(() -> target.join(NOW)).isInstanceOf(EventNotJoinableException.class);
    }

    @Test
    void cancellingAnInvitationIsNotAnExpulsion() {
        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var target = participant(ParticipantRole.MEMBER, ParticipantStatus.INVITED);

        target.removeBy(owner, NOW);

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.LEFT);
    }

    @Test
    void aMemberCannotRemoveAnyone() {
        var member = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);
        var target = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> target.removeBy(member, NOW)).isInstanceOf(ParticipantNotRemovableException.class);
    }

    @Test
    void anOrganizerWhoLeftCannotRemoveAnyone() {
        var admin = participant(ParticipantRole.ADMIN, ParticipantStatus.LEFT);
        var target = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> target.removeBy(admin, NOW)).isInstanceOf(ParticipantNotRemovableException.class);
    }

    @Test
    void nobodyRemovesTheOwner() {
        var admin = participant(ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);
        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> owner.removeBy(admin, NOW)).isInstanceOf(ParticipantNotRemovableException.class);
    }

    @Test
    void nobodyRemovesThemselvesEvenIfTheRowIsLoadedTwice() {
        UUID adminId = UUID.randomUUID();
        var actor = new EventParticipant(eventId, adminId, ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED, null,
                null, null, NOW, NOW);
        var target = new EventParticipant(eventId, adminId, ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED, null,
                null, null, NOW, NOW);

        assertThatThrownBy(() -> target.removeBy(actor, NOW)).isInstanceOf(ParticipantNotRemovableException.class);
    }

    @Test
    void onlyTheOwnerRemovesAnAdmin() {
        var admin = participant(ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);
        var otherAdmin = participant(ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);
        assertThatThrownBy(() -> otherAdmin.removeBy(admin, NOW))
                .isInstanceOf(ParticipantNotRemovableException.class);

        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        otherAdmin.removeBy(owner, NOW);
        assertThat(otherAdmin.getStatus()).isEqualTo(ParticipantStatus.REMOVED);
        assertThat(otherAdmin.getRole()).isEqualTo(ParticipantRole.MEMBER); // si vuelve, vuelve sin ser admin
    }

    @Test
    void removingSomeoneWhoAlreadyLeftFails() {
        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var target = participant(ParticipantRole.MEMBER, ParticipantStatus.LEFT);

        assertThatThrownBy(() -> target.removeBy(owner, NOW)).isInstanceOf(NotParticipantException.class);
    }

    @ParameterizedTest
    @EnumSource(value = ParticipantRole.class, names = {"OWNER", "ADMIN"})
    void organizersPromoteAMember(ParticipantRole actorRole) {
        var actor = participant(actorRole, ParticipantStatus.ACCEPTED);
        var target = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        assertThat(target.changeRoleBy(actor, ParticipantRole.ADMIN, NOW)).isTrue();
        assertThat(target.getRole()).isEqualTo(ParticipantRole.ADMIN);
        assertThat(target.changeRoleBy(actor, ParticipantRole.ADMIN, NOW)).isFalse(); // ya lo era
    }

    @Test
    void aMemberCannotPromoteAnyone() {
        var member = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);
        var target = participant(ParticipantRole.MEMBER, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> target.changeRoleBy(member, ParticipantRole.ADMIN, NOW))
                .isInstanceOf(RoleChangeNotAllowedException.class);
    }

    @Test
    void onlyTheOwnerDemotesAnAdmin() {
        var admin = participant(ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);
        var otherAdmin = participant(ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);
        assertThatThrownBy(() -> otherAdmin.changeRoleBy(admin, ParticipantRole.MEMBER, NOW))
                .isInstanceOf(RoleChangeNotAllowedException.class);

        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        assertThat(otherAdmin.changeRoleBy(owner, ParticipantRole.MEMBER, NOW)).isTrue();
        assertThat(otherAdmin.getRole()).isEqualTo(ParticipantRole.MEMBER);
    }

    @Test
    void theOwnerRoleNeverMoves() {
        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var admin = participant(ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);

        assertThatThrownBy(() -> owner.changeRoleBy(admin, ParticipantRole.ADMIN, NOW))
                .isInstanceOf(RoleChangeNotAllowedException.class);
        assertThatThrownBy(() -> owner.changeRoleBy(owner, ParticipantRole.MEMBER, NOW))
                .isInstanceOf(RoleChangeNotAllowedException.class);
        assertThatThrownBy(() -> admin.changeRoleBy(owner, ParticipantRole.OWNER, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @EnumSource(value = ParticipantStatus.class, names = "ACCEPTED", mode = EnumSource.Mode.EXCLUDE)
    void onlyAcceptedParticipantsCanBeAdmins(ParticipantStatus status) {
        var owner = participant(ParticipantRole.OWNER, ParticipantStatus.ACCEPTED);
        var target = participant(ParticipantRole.MEMBER, status);

        assertThatThrownBy(() -> target.changeRoleBy(owner, ParticipantRole.ADMIN, NOW))
                .isInstanceOf(ParticipantNotFoundException.class);
    }

    @Test
    void anAdminWhoLeavesComesBackAsAMember() {
        var admin = participant(ParticipantRole.ADMIN, ParticipantStatus.ACCEPTED);

        admin.leave(NOW);
        admin.join(NOW);

        assertThat(admin.getStatus()).isEqualTo(ParticipantStatus.ACCEPTED);
        assertThat(admin.getRole()).isEqualTo(ParticipantRole.MEMBER);
    }

    private EventParticipant participant(ParticipantRole role, ParticipantStatus status) {
        return new EventParticipant(eventId, UUID.randomUUID(), role, status, null, null, null, NOW, NOW);
    }
}
