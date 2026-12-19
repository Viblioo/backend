package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Expulsar de un plan, por HTTP contra la BD real: el expulsado no vuelve si no le invita un organizador. */
class RemovedParticipantIntegrationTest extends IntegrationTest {

    private static final String EVENT = "/api/v1/events/{id}";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private TestUser owner;
    private TestUser member;
    private TestUser removed;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        owner = user("owner");
        member = user("member");
        removed = user("removed");
        friends(owner, removed);
        friends(member, removed);
    }

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM event WHERE owner_id = ?", id);
        });
        createdUsers.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
    }

    @Test
    void cannotRejoinUntilAnOrganizerInvitesAgain() throws Exception {
        UUID event = event("public");
        call(member, post(EVENT + "/join", event)).andExpect(status().isOk());
        call(removed, post(EVENT + "/join", event)).andExpect(status().isOk());
        call(owner, delete(EVENT + "/participants/{user}", event, removed.id())).andExpect(status().isNoContent());

        call(removed, post(EVENT + "/join", event))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Te han expulsado de este evento y no puedes volver a unirte"));
        call(removed, get(EVENT + "/messages", event)).andExpect(status().isForbidden());
        call(removed, get(EVENT, event)).andExpect(jsonPath("$.viewerStatus").value("removed"));

        invite(member, event).andExpect(jsonPath("$.skipped[0].reason").value("removed"));
        call(removed, post(EVENT + "/join", event)).andExpect(status().isForbidden());

        invite(owner, event).andExpect(jsonPath("$.invited[0]").value(removed.id().toString()));
        call(removed, post(EVENT + "/join", event)).andExpect(status().isOk());
    }

    @Test
    void whoLeavesAloneCanComeBack() throws Exception {
        UUID event = event("public");
        call(removed, post(EVENT + "/join", event)).andExpect(status().isOk());
        call(removed, post(EVENT + "/leave", event)).andExpect(status().isOk());

        call(removed, post(EVENT + "/join", event)).andExpect(status().isOk());
    }

    @Test
    void aPrivateEventDisappearsForTheRemoved() throws Exception {
        UUID event = event("private");
        invite(owner, event).andExpect(status().isOk());
        call(removed, post(EVENT + "/join", event)).andExpect(status().isOk());
        call(owner, delete(EVENT + "/participants/{user}", event, removed.id())).andExpect(status().isNoContent());

        call(removed, get(EVENT, event)).andExpect(status().isNotFound());
        call(removed, post(EVENT + "/join", event)).andExpect(status().isNotFound());
    }

    private ResultActions invite(TestUser inviter, UUID event) throws Exception {
        return call(inviter, post(EVENT + "/participants/invitations", event).contentType(MediaType.APPLICATION_JSON)
                .content("{\"userIds\":[\"" + removed.id() + "\"]}"));
    }

    private UUID event(String visibility) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO event (id, owner_id, title, category_id, starts_at, ends_at, visibility, currency, status)
                VALUES (?, ?, 'Rooftop', (SELECT min(id) FROM category), now() + interval '1 day',
                        now() + interval '2 days', ?, 'EUR', 'active')
                """, id, owner.id(), visibility);
        jdbc.update(
                "INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, 'owner', 'accepted')",
                id, owner.id());
        return id;
    }

    private void friends(TestUser one, TestUser other) {
        jdbc.update("INSERT INTO follow (follower_id, followed_id) VALUES (?, ?), (?, ?)", one.id(), other.id(),
                other.id(), one.id());
        jdbc.update(
                "INSERT INTO friendship (user_a, user_b) VALUES (LEAST(?::uuid, ?::uuid), GREATEST(?::uuid, ?::uuid))",
                one.id(), other.id(), one.id(), other.id());
    }

    private record TestUser(UUID id, String token) {
    }

    private TestUser user(String suffix) {
        UUID id = UUID.randomUUID();
        String username = "k" + id.toString().substring(0, 6) + "_" + suffix;
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, ?, 'x', 'Nombre', DATE '2000-01-01', 'active')
                """, id, username, username + "@example.com");
        createdUsers.add(id);
        return new TestUser(id, sessions.create(id));
    }

    private ResultActions call(TestUser as, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }
}
