package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** GET /users/{id} y /users/search por HTTP contra la BD real. */
class UserProfileIntegrationTest extends IntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    /** Prefijo único por ejecución para que la búsqueda no encuentre usuarios de la BD de desarrollo. */
    private final String tag = "p" + UUID.randomUUID().toString().substring(0, 6);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    @Test
    void profileShowsNameCountersAndRelationship() throws Exception {
        var ana = user("ana", "Ana", "active", true);
        var luis = user("luis", "Luis", "active", false);
        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isOk());
        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(jsonPath("$.status").value("requested"));

        call(ana, get("/api/v1/users/{id}", luis.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(luis.username()))
                .andExpect(jsonPath("$.firstName").value("Luis"))
                .andExpect(jsonPath("$.avatarUrl").isEmpty())
                .andExpect(jsonPath("$.isPrivate").value(false))
                .andExpect(jsonPath("$.followers").value(1))
                .andExpect(jsonPath("$.following").value(0))
                .andExpect(jsonPath("$.relationship.following").value(true))
                .andExpect(jsonPath("$.relationship.followedBy").value(false))
                .andExpect(jsonPath("$.relationship.friends").value(false))
                .andExpect(jsonPath("$.relationship.requestReceived").value(true))
                .andExpect(jsonPath("$.relationship.blockedBy").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());

        call(luis, get("/api/v1/users/{id}", ana.id()))
                .andExpect(jsonPath("$.relationship.requestSent").value(true))
                .andExpect(jsonPath("$.relationship.followedBy").value(true));

        call(ana, get("/api/v1/users/{id}", ana.id())).andExpect(jsonPath("$.relationship").isEmpty());
    }

    @Test
    void blockedByThemIs404ButBlockedByMeIsVisible() throws Exception {
        var ana = user("ana", "Ana", "active", false);
        var luis = user("luis", "Luis", "active", false);
        call(ana, post("/api/v1/users/{id}/block", luis.id())).andExpect(status().isNoContent());

        call(luis, get("/api/v1/users/{id}", ana.id())).andExpect(status().isNotFound());
        call(ana, get("/api/v1/users/{id}", luis.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.relationship.blocking").value(true));

        call(ana, get("/api/v1/users/search").param("q", tag)).andExpect(jsonPath("$.length()").value(0));
        call(luis, get("/api/v1/users/search").param("q", tag)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void missingOrInactiveUserIs404() throws Exception {
        var ana = user("ana", "Ana", "active", false);
        var pending = user("pend", "Pend", "pending", false);

        call(ana, get("/api/v1/users/{id}", UUID.randomUUID())).andExpect(status().isNotFound());
        call(ana, get("/api/v1/users/{id}", pending.id())).andExpect(status().isNotFound());
    }

    @Test
    void searchByUsernameOrNameRanksExactAndPrefixFirst() throws Exception {
        var me = user("me", "Yo", "active", false);
        var exact = user("", "Exacto", "active", false); // username == tag
        var prefix = user("zz", "Prefijo", "active", true); // empieza por el tag
        var byName = user("x", "Nombre", "active", false);
        // Solo coincide por el nombre: el username ya no lleva el tag
        jdbc.update("UPDATE users SET username = ?, first_name = ? WHERE id = ?",
                "n" + UUID.randomUUID().toString().substring(0, 8), "Nombre" + tag, byName.id());
        user("off", "Off", "suspended", false); // no activo: no sale

        call(me, get("/api/v1/users/search").param("q", tag.toUpperCase())).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(exact.id().toString()))
                .andExpect(jsonPath("$[1].id").value(prefix.id().toString()))
                .andExpect(jsonPath("$[1].isPrivate").value(true))
                .andExpect(jsonPath("$[2].id").value(byName.id().toString()));

        call(me, get("/api/v1/users/search").param("q", tag).param("limit", "1"))
                .andExpect(jsonPath("$.length()").value(1));
        call(me, get("/api/v1/users/search").param("q", tag + "%_")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        call(me, get("/api/v1/users/search").param("q", tag + "_z_")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        call(me, get("/api/v1/users/search").param("q", "a")).andExpect(status().isBadRequest());
    }

    @Test
    void searchMatchesFullName() throws Exception {
        var me = user("me", "Yo", "active", false);
        var target = user("t", "Marta", "active", false);
        jdbc.update("UPDATE users SET last_name = ? WHERE id = ?", "Gil" + tag, target.id());

        call(me, get("/api/v1/users/search").param("q", "marta gil" + tag))
                .andExpect(jsonPath("$[0].id").value(target.id().toString()));
    }

    private record TestUser(UUID id, String username, String token) {
    }

    /** username = tag + suffix (si suffix está vacío, exactamente el tag). */
    private TestUser user(String suffix, String firstName, String status, boolean isPrivate) {
        UUID id = UUID.randomUUID();
        String username = suffix.isEmpty() ? tag : tag + "_" + suffix;
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status, is_private)
                VALUES (?, ?, ?, 'x', ?, DATE '2000-01-01', ?, ?)
                """, id, username, username + "@example.com", firstName, status, isPrivate);
        createdUsers.add(id);
        return new TestUser(id, username, sessions.create(id));
    }

    private ResultActions call(TestUser as, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }
}
