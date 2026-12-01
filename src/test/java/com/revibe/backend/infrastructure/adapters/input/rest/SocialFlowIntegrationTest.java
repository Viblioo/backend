package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
import tools.jackson.databind.json.JsonMapper;

/** Endpoints sociales por HTTP (seguridad incluida) contra la BD y el Redis reales. */
class SocialFlowIntegrationTest extends IntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM users WHERE id = ?", id); // ON DELETE CASCADE se lleva lo social
        });
    }

    @Test
    void mutualFollowOfPublicAccountsMakesFriends() throws Exception {
        var ana = user(false);
        var luis = user(false);

        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("following"));
        call(ana, get("/api/v1/users/me/friends")).andExpect(jsonPath("$.userIds.length()").value(0));

        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());

        call(ana, get("/api/v1/users/me/friends")).andExpect(jsonPath("$.userIds[0]").value(luis.id().toString()));
        call(ana, get("/api/v1/users/{id}/follow-stats", ana.id()))
                .andExpect(jsonPath("$.followers").value(1))
                .andExpect(jsonPath("$.following").value(1));

        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isConflict());

        call(ana, delete("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isNoContent());
        call(luis, get("/api/v1/users/me/friends")).andExpect(jsonPath("$.userIds.length()").value(0));
        call(ana, delete("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isNotFound());
    }

    @Test
    void privateAccountRequestFlow() throws Exception {
        var ana = user(false);
        var luis = user(true);

        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("requested"));
        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isConflict());
        assertThat(followAddedEvents(ana.id(), luis.id())).isZero(); // pendiente: aún no le sigue en el grafo

        String requestId = field(call(ana, get("/api/v1/follow-requests/sent")), "/0/id");
        call(luis, get("/api/v1/follow-requests/received")).andExpect(jsonPath("$[0].id").value(requestId))
                .andExpect(jsonPath("$[0].status").value("pending"));

        // El emisor no acepta ni rechaza; el receptor no cancela
        call(ana, post("/api/v1/follow-requests/{id}/accept", requestId)).andExpect(status().isNotFound());
        call(ana, post("/api/v1/follow-requests/{id}/reject", requestId)).andExpect(status().isNotFound());
        call(luis, delete("/api/v1/follow-requests/{id}", requestId)).andExpect(status().isNotFound());

        call(luis, post("/api/v1/follow-requests/{id}/accept", requestId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("accepted"));
        call(luis, post("/api/v1/follow-requests/{id}/accept", requestId)).andExpect(status().isConflict());
        assertThat(followAddedEvents(ana.id(), luis.id())).isEqualTo(1);

        call(luis, get("/api/v1/users/{id}/follow-stats", luis.id())).andExpect(jsonPath("$.followers").value(1));
        call(luis, get("/api/v1/follow-requests/received")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void senderCancelsRequest() throws Exception {
        var ana = user(false);
        var luis = user(true);
        call(ana, post("/api/v1/users/{id}/follow", luis.id()));
        String requestId = field(call(ana, get("/api/v1/follow-requests/sent")), "/0/id");

        call(ana, delete("/api/v1/follow-requests/{id}", requestId)).andExpect(status().isNoContent());

        call(luis, get("/api/v1/follow-requests/received")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void removeFollowerBreaksFriendship() throws Exception {
        var ana = user(false);
        var luis = user(false);
        call(ana, post("/api/v1/users/{id}/follow", luis.id()));
        call(luis, post("/api/v1/users/{id}/follow", ana.id()));

        call(ana, delete("/api/v1/users/me/followers/{id}", luis.id())).andExpect(status().isNoContent());

        call(ana, get("/api/v1/users/me/friends")).andExpect(jsonPath("$.userIds.length()").value(0));
        call(ana, get("/api/v1/users/{id}/follow-stats", ana.id()))
                .andExpect(jsonPath("$.followers").value(0))
                .andExpect(jsonPath("$.following").value(1));
    }

    @Test
    void blockBreaksEverythingAndHidesTheUser() throws Exception {
        var ana = user(false);
        var luis = user(false);
        call(ana, post("/api/v1/users/{id}/follow", luis.id()));
        call(luis, post("/api/v1/users/{id}/follow", ana.id()));

        call(ana, post("/api/v1/users/{id}/block", luis.id())).andExpect(status().isNoContent());
        call(ana, post("/api/v1/users/{id}/block", luis.id())).andExpect(status().isNoContent()); // idempotente

        call(ana, get("/api/v1/users/me/blocked")).andExpect(jsonPath("$.userIds[0]").value(luis.id().toString()));
        call(ana, get("/api/v1/users/me/friends")).andExpect(jsonPath("$.userIds.length()").value(0));
        call(luis, get("/api/v1/users/{id}/follow-stats", luis.id()))
                .andExpect(jsonPath("$.followers").value(0))
                .andExpect(jsonPath("$.following").value(0));
        // Para el bloqueado, el que le bloqueó "no existe"
        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isNotFound());
        call(luis, get("/api/v1/users/{id}/follow-stats", ana.id())).andExpect(status().isNotFound());

        call(ana, delete("/api/v1/users/{id}/block", luis.id())).andExpect(status().isNoContent());
        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
    }

    @Test
    void selfActionsAndMissingTokenAreRejected() throws Exception {
        var ana = user(false);

        call(ana, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isBadRequest());
        call(ana, post("/api/v1/users/{id}/block", ana.id())).andExpect(status().isBadRequest());
        call(ana, post("/api/v1/users/{id}/follow", UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/users/me/friends")).andExpect(status().isUnauthorized());
        call(ana, get("/api/v1/users/{id}/follow-stats", UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void goingPublicAcceptsPendingRequests() throws Exception {
        var ana = user(false);
        var luis = user(true);
        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(jsonPath("$.status").value("requested"));

        call(luis, post("/api/v1/users/me/visibility").contentType(MediaType.APPLICATION_JSON)
                .content("{\"isPrivate\":false}")).andExpect(status().is2xxSuccessful());

        call(luis, get("/api/v1/follow-requests/received")).andExpect(jsonPath("$.length()").value(0));
        call(luis, get("/api/v1/users/{id}/follow-stats", luis.id())).andExpect(jsonPath("$.followers").value(1));
        assertThat(followAddedEvents(ana.id(), luis.id())).isEqualTo(1);
        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isConflict());
    }

    @Test
    void simultaneousReciprocalFollowsStillMakeFriends() throws Exception {
        // Sin el candado por pareja, cada transacción no ve el follow del otro y a veces no se crea la amistad
        for (int i = 0; i < 10; i++) {
            var ana = user(false);
            var luis = user(false);
            var start = new CountDownLatch(1);
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<Integer> first = pool.submit(() -> followAfter(start, ana, luis));
                Future<Integer> second = pool.submit(() -> followAfter(start, luis, ana));
                start.countDown();
                assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(200);
                assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(200);
            }
            call(ana, get("/api/v1/users/me/friends")).andExpect(jsonPath("$.userIds[0]").value(luis.id().toString()));
        }
    }

    private int followAfter(CountDownLatch start, TestUser from, TestUser to) throws Exception {
        start.await();
        return call(from, post("/api/v1/users/{id}/follow", to.id())).andReturn().getResponse().getStatus();
    }

    private record TestUser(UUID id, String token) {
    }

    private TestUser user(boolean isPrivate) {
        UUID id = UUID.randomUUID();
        String name = "s_" + id.toString().replace("-", "").substring(20);
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status, is_private)
                VALUES (?, ?, ?, 'x', 'Test', DATE '2000-01-01', 'active', ?)
                """, id, name, name + "@example.com", isPrivate);
        createdUsers.add(id);
        return new TestUser(id, sessions.create(id));
    }

    /** Filas FOLLOW_ADDED de follower a followed en graph_outbox. */
    private int followAddedEvents(UUID follower, UUID followed) {
        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM graph_outbox
                 WHERE event_type = 'FOLLOW_ADDED'
                   AND payload->>'followerId' = ? AND payload->>'followedId' = ?
                """, Integer.class, follower.toString(), followed.toString());
        return count == null ? 0 : count;
    }

    private ResultActions call(TestUser as, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }

    private static String field(ResultActions result, String pointer) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString()).at(pointer).asString();
    }
}
