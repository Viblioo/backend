package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import tools.jackson.databind.json.JsonMapper;

/** La feed por HTTP contra el PostgreSQL de docker-compose: a quién se ve, en qué orden y cómo se pagina. */
class FeedHttpIntegrationTest extends IntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String HASH = "LEHV6nWB2yk8pyo0adR*.7kCMdnj";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final List<UUID> createdEvents = new ArrayList<>();
    private TestUser me;
    private TestUser followed;
    private TestUser stranger;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        me = user();
        followed = user();
        stranger = user();
        eventId = endedEvent(me, followed, stranger);
        jdbc.update("INSERT INTO follow (follower_id, followed_id) VALUES (?, ?)", me.id(), followed.id());
    }

    @AfterEach
    void cleanUp() {
        createdEvents.forEach(id -> jdbc.update("DELETE FROM event WHERE id = ?", id));
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    @Test
    void ownAndFollowedPostsNewestFirst() throws Exception {
        UUID oldest = post(me, "3 minutes");
        UUID middle = post(followed, "2 minutes");
        post(stranger, "1 minute"); // no lo sigo
        UUID newest = post(followed, "0 minutes");

        call(me, get("/api/v1/feed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posts.length()").value(3))
                .andExpect(jsonPath("$.posts[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.posts[0].author.id").value(followed.id().toString()))
                .andExpect(jsonPath("$.posts[0].cover.url").isNotEmpty())
                .andExpect(jsonPath("$.posts[1].id").value(middle.toString()))
                .andExpect(jsonPath("$.posts[2].id").value(oldest.toString()))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());

        // Quien no sigue a nadie solo ve lo suyo
        call(followed, get("/api/v1/feed"))
                .andExpect(jsonPath("$.posts.length()").value(2))
                .andExpect(jsonPath("$.posts[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.posts[1].id").value(middle.toString()));
    }

    @Test
    void pagesWithTheCursor() throws Exception {
        UUID older = post(me, "2 minutes");
        UUID middle = post(followed, "1 minute");
        UUID newest = post(me, "0 minutes");

        String cursor = JSON.readTree(call(me, get("/api/v1/feed").param("limit", "2"))
                .andExpect(jsonPath("$.posts[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.posts[1].id").value(middle.toString()))
                .andExpect(jsonPath("$.nextCursor").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString()).get("nextCursor").asString();

        call(me, get("/api/v1/feed").param("limit", "2").param("cursor", cursor))
                .andExpect(jsonPath("$.posts.length()").value(1))
                .andExpect(jsonPath("$.posts[0].id").value(older.toString()))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());

        call(me, get("/api/v1/feed").param("cursor", "no-es-un-cursor"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.cursor").exists());
    }

    @Test
    void hidesBlockedAuthorsAndPostsWithoutPhotos() throws Exception {
        UUID followedPost = post(followed, "1 minute");
        UUID emptied = post(me, "0 minutes");
        jdbc.update(
                "UPDATE photo SET status = 'deleted' WHERE id IN (SELECT photo_id FROM post_photo WHERE post_id = ?)",
                emptied);

        call(me, get("/api/v1/feed"))
                .andExpect(jsonPath("$.posts.length()").value(1))
                .andExpect(jsonPath("$.posts[0].id").value(followedPost.toString()));

        // Un bloqueo en cualquier sentido lo saca, aunque siga habiendo un follow
        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", followed.id(), me.id());
        call(me, get("/api/v1/feed")).andExpect(jsonPath("$.posts.length()").value(0));

        jdbc.update("DELETE FROM user_block WHERE blocker_id = ?", followed.id());
        jdbc.update("UPDATE users SET status = 'suspended' WHERE id = ?", followed.id());
        call(me, get("/api/v1/feed")).andExpect(jsonPath("$.posts.length()").value(0));

        mvc.perform(get("/api/v1/feed")).andExpect(status().isUnauthorized());
    }

    @Test
    void postsOfAUserNewestFirstWithCursor() throws Exception {
        UUID oldest = post(stranger, "3 minutes");
        post(me, "2 minutes"); // de otra persona: no sale
        UUID middle = post(stranger, "1 minute");
        UUID newest = post(stranger, "0 minutes");
        String url = "/api/v1/users/" + stranger.id() + "/posts";

        // Cuenta pública: se ve sin seguirla
        String cursor = JSON.readTree(call(me, get(url).param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posts.length()").value(2))
                .andExpect(jsonPath("$.posts[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.posts[0].author.id").value(stranger.id().toString()))
                .andExpect(jsonPath("$.posts[0].cover.url").isNotEmpty())
                .andExpect(jsonPath("$.posts[1].id").value(middle.toString()))
                .andReturn()
                .getResponse()
                .getContentAsString()).get("nextCursor").asString();
        call(me, get(url).param("limit", "2").param("cursor", cursor))
                .andExpect(jsonPath("$.posts.length()").value(1))
                .andExpect(jsonPath("$.posts[0].id").value(oldest.toString()))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());

        call(me, get(url).param("cursor", "no-es-un-cursor")).andExpect(status().isBadRequest());
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    @Test
    void postsOfAUserFollowTheProfileRules() throws Exception {
        UUID visible = post(followed, "1 minute");
        UUID emptied = post(followed, "0 minutes");
        jdbc.update(
                "UPDATE photo SET status = 'deleted' WHERE id IN (SELECT photo_id FROM post_photo WHERE post_id = ?)",
                emptied);
        jdbc.update("UPDATE users SET is_private = true WHERE id = ?", followed.id());
        String url = "/api/v1/users/" + followed.id() + "/posts";

        // Privada: la ven quien la sigue y su dueño, y no sale la que se quedó sin fotos
        for (TestUser allowed : List.of(me, followed)) {
            call(allowed, get(url))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.posts.length()").value(1))
                    .andExpect(jsonPath("$.posts[0].id").value(visible.toString()));
        }
        call(stranger, get(url)).andExpect(status().isForbidden());

        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", followed.id(), me.id());
        call(me, get(url)).andExpect(status().isNotFound());
        call(me, get("/api/v1/users/{id}/posts", UUID.randomUUID())).andExpect(status().isNotFound());
    }

    /** Una publicación con una foto nueva del plan, creada hace {@code ago} (intervalo de PostgreSQL). */
    private UUID post(TestUser author, String ago) {
        UUID photoId = jdbc.queryForObject(
                """
                        INSERT INTO photo (id, album_id, uploader_id, storage_key, content_type, size_bytes, width, height,
                                           blur_hash, status, uploaded_at)
                        SELECT gen_random_uuid(), a.id, ?, 'test/' || gen_random_uuid() || '.jpg', 'image/jpeg', 100, 10, 10,
                               ?, 'ready', now()
                          FROM album a WHERE a.event_id = ?
                        RETURNING id
                        """,
                UUID.class, author.id(), HASH, eventId);
        // En una sola sentencia: la portada (fk_post_cover) se comprueba al cerrar la transacción
        UUID postId = jdbc.queryForObject(
                """
                        WITH p AS (
                          INSERT INTO post (author_id, event_id, title, place_name, lat, lon, cover_photo_id, created_at)
                          VALUES (?, ?, 'Cena', 'Madrid', 40.416775, -3.70379, ?, now() - ?::interval)
                          RETURNING id, cover_photo_id)
                        INSERT INTO post_photo (post_id, photo_id, position)
                        SELECT id, cover_photo_id, 0 FROM p
                        RETURNING post_id
                        """,
                UUID.class, author.id(), eventId, photoId, ago);
        return postId;
    }

    /** Un plan ya terminado (álbum revelado) con sus participantes aceptados; el primero es el organizador. */
    private UUID endedEvent(TestUser... participants) {
        UUID id = jdbc.queryForObject(
                """
                        INSERT INTO event (owner_id, title, category_id, starts_at, ends_at, visibility)
                        VALUES (?, 'Cena', (SELECT min(id) FROM category), now() - interval '3 hours', now() - interval '1 hour', 'private') RETURNING id
                        """,
                UUID.class, participants[0].id());
        createdEvents.add(id);
        jdbc.update("INSERT INTO album (event_id) VALUES (?)", id);
        for (int i = 0; i < participants.length; i++) {
            jdbc.update("INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, ?, 'accepted')",
                    id, participants[i].id(), i == 0 ? "owner" : "member");
        }
        return id;
    }

    private record TestUser(UUID id, String token) {
    }

    private TestUser user() {
        UUID id = UUID.randomUUID();
        String name = "f_" + id.toString().replace("-", "").substring(20);
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, ?, 'x', 'Test', DATE '2000-01-01', 'active')
                """, id, name, name + "@example.com");
        createdUsers.add(id);
        return new TestUser(id, sessions.create(id));
    }

    private ResultActions call(TestUser as, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }
}
