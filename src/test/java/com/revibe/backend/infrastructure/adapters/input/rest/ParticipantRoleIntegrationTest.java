package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revibe.backend.support.HttpIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Dar y quitar el rol de admin de un plan, por HTTP contra la BD real. */
class ParticipantRoleIntegrationTest extends HttpIntegrationTest {

    private static final String EVENT = "/api/v1/events/{id}";
    private static final String PARTICIPANT = EVENT + "/participants/{user}";

    private TestUser owner;
    private TestUser ana;
    private TestUser luis;
    private TestUser eva;
    private UUID event;

    @BeforeEach
    void setUp() {
        owner = user("owner");
        ana = user("ana");
        luis = user("luis");
        eva = user("eva");
        event = event(owner, "public");
        participant(event, ana, "accepted");
        participant(event, luis, "accepted");
        participant(event, eva, "accepted");
    }

    @Test
    void ownerAndAdminsPromoteButOnlyTheOwnerDemotes() throws Exception {
        setRole(owner, ana, "admin").andExpect(status().isNoContent());
        setRole(ana, luis, "admin").andExpect(status().isNoContent());
        setRole(ana, luis, "admin").andExpect(status().isNoContent()); // repetirlo no falla
        assertThat(roleOf(ana)).isEqualTo("admin");
        assertThat(roleOf(luis)).isEqualTo("admin");

        setRole(ana, luis, "member").andExpect(status().isForbidden());
        assertThat(roleOf(luis)).isEqualTo("admin");

        setRole(owner, luis, "member").andExpect(status().isNoContent());
        assertThat(roleOf(luis)).isEqualTo("member");
    }

    @Test
    void aNewAdminRemovesMembersButNotOtherAdmins() throws Exception {
        setRole(owner, ana, "admin").andExpect(status().isNoContent());
        setRole(owner, luis, "admin").andExpect(status().isNoContent());

        call(ana, delete(PARTICIPANT, event, eva.id())).andExpect(status().isNoContent());
        call(ana, delete(PARTICIPANT, event, luis.id())).andExpect(status().isForbidden());
    }

    @Test
    void membersAndOutsidersCannotChangeRoles() throws Exception {
        setRole(ana, luis, "admin").andExpect(status().isForbidden());
        setRole(ana, ana, "admin").andExpect(status().isForbidden());
        setRole(user("outsider"), luis, "admin").andExpect(status().isForbidden());
        assertThat(roleOf(luis)).isEqualTo("member");
    }

    @Test
    void nobodyChangesTheOwner() throws Exception {
        setRole(owner, ana, "admin").andExpect(status().isNoContent());

        setRole(ana, owner, "member").andExpect(status().isForbidden());
        setRole(owner, owner, "admin").andExpect(status().isForbidden());
        assertThat(roleOf(owner)).isEqualTo("owner");
    }

    @Test
    void theTargetHasToBeInThePlan() throws Exception {
        TestUser invited = user("invited");
        participant(event, invited, "invited");

        setRole(owner, invited, "admin").andExpect(status().isNotFound());
        setRole(owner, user("stranger"), "admin").andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminAndMemberAreValidRoles() throws Exception {
        setRole(owner, ana, "owner").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.role").exists());
        call(owner, put(PARTICIPANT + "/role", event, ana.id()), "{}").andExpect(status().isBadRequest());
        assertThat(roleOf(ana)).isEqualTo("member");
    }

    @Test
    void adminsEditThePlanUntilTheyLoseTheRole() throws Exception {
        editTitle(ana, event).andExpect(status().isForbidden());

        setRole(owner, ana, "admin").andExpect(status().isNoContent());
        editTitle(ana, event).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Nuevo"));

        setRole(owner, ana, "member").andExpect(status().isNoContent());
        editTitle(ana, event).andExpect(status().isForbidden());
    }

    @Test
    void onlyOrganizersEditAPrivatePlan() throws Exception {
        UUID hidden = event(owner, "private");
        participant(hidden, ana, "accepted");
        editTitle(ana, hidden).andExpect(status().isNotFound());

        jdbc.update("UPDATE event_participant SET role = 'admin' WHERE event_id = ? AND user_id = ?", hidden,
                ana.id());
        editTitle(ana, hidden).andExpect(status().isOk());
    }

    @Test
    void anAdminWhoLeavesComesBackAsAMember() throws Exception {
        setRole(owner, ana, "admin").andExpect(status().isNoContent());

        call(ana, post(EVENT + "/leave", event)).andExpect(status().isOk());
        editTitle(ana, event).andExpect(status().isForbidden());
        call(ana, post(EVENT + "/join", event)).andExpect(status().isOk());

        assertThat(roleOf(ana)).isEqualTo("member");
    }

    private ResultActions editTitle(TestUser as, UUID eventId) throws Exception {
        return call(as, patch(EVENT, eventId), "{\"title\":\"Nuevo\"}");
    }

    private ResultActions setRole(TestUser as, TestUser target, String role) throws Exception {
        return call(as, put(PARTICIPANT + "/role", event, target.id()), "{\"role\":\"" + role + "\"}");
    }

    private String roleOf(TestUser user) {
        return jdbc.queryForObject("SELECT role FROM event_participant WHERE event_id = ? AND user_id = ?",
                String.class, event, user.id());
    }
}
