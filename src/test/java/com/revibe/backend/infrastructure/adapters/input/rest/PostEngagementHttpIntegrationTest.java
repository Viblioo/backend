package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import tools.jackson.databind.json.JsonMapper;

/** Ver una publicación, likes y comentarios por HTTP contra el PostgreSQL de docker-compose. */
class PostEngagementHttpIntegrationTest extends IntegrationTest {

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
    private TestUser author;
    private TestUser follower;
    private TestUser stranger;
    private UUID postId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        author = user();
        follower = user();
        stranger = user();
        jdbc.update("INSERT INTO follow (follower_id, followed_id) VALUES (?, ?)", follower.id(), author.id());
        postId = publishedPost(author);
    }

    private static final String COMMENT_LIKE = "/api/v1/posts/{p}/comments/{c}/like";
    private static final String REPLIES = "/api/v1/posts/{p}/comments/{c}/replies";

    @AfterEach
    void cleanUp() {
        createdEvents.forEach(id -> jdbc.update("DELETE FROM event WHERE id = ?", id));
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    @Test
    void likesAreIdempotentAndShowUpInThePostAndTheFeed() throws Exception {
        call(follower, put("/api/v1/posts/{id}/like", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.likedByMe").value(true));
        call(follower, put("/api/v1/posts/{id}/like", postId)).andExpect(jsonPath("$.likeCount").value(1));
        call(stranger, put("/api/v1/posts/{id}/like", postId)).andExpect(jsonPath("$.likeCount").value(2));

        call(author, get("/api/v1/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(2))
                .andExpect(jsonPath("$.likedByMe").value(false));
        call(follower, get("/api/v1/feed"))
                .andExpect(jsonPath("$.posts[0].id").value(postId.toString()))
                .andExpect(jsonPath("$.posts[0].likeCount").value(2))
                .andExpect(jsonPath("$.posts[0].likedByMe").value(true));

        call(follower, delete("/api/v1/posts/{id}/like", postId))
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.likedByMe").value(false));
        call(follower, delete("/api/v1/posts/{id}/like", postId)).andExpect(jsonPath("$.likeCount").value(1));
    }

    @Test
    void privateAccountsOnlyForFollowersAndBlocksHideEverything() throws Exception {
        jdbc.update("UPDATE users SET is_private = true WHERE id = ?", author.id());

        call(follower, get("/api/v1/posts/{id}", postId)).andExpect(status().isOk());
        call(stranger, get("/api/v1/posts/{id}", postId)).andExpect(status().isNotFound());
        call(stranger, put("/api/v1/posts/{id}/like", postId)).andExpect(status().isNotFound());
        call(stranger, get("/api/v1/posts/{id}/comments", postId)).andExpect(status().isNotFound());

        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", author.id(), follower.id());
        call(follower, get("/api/v1/posts/{id}", postId)).andExpect(status().isNotFound());
        call(follower, post("/api/v1/posts/{id}/comments", postId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"Hola\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void commentsInOrderAndWhoCanDeleteThem() throws Exception {
        String first = commentId(call(follower, post("/api/v1/posts/{id}/comments", postId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"  Primera  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("Primera"))
                .andExpect(jsonPath("$.author.id").value(follower.id().toString()))
                .andExpect(jsonPath("$.canDelete").value(true)));
        String second = commentId(call(stranger, post("/api/v1/posts/{id}/comments", postId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"Segunda\"}"))
                .andExpect(status().isCreated()));

        call(follower, get("/api/v1/posts/{id}/comments", postId).param("limit", "1"))
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].id").value(first))
                .andExpect(jsonPath("$.nextCursor").isNotEmpty());
        call(author, get("/api/v1/posts/{id}/comments", postId))
                .andExpect(jsonPath("$.comments[0].id").value(first))
                .andExpect(jsonPath("$.comments[1].id").value(second))
                .andExpect(jsonPath("$.comments[1].canDelete").value(true)); // es su publicación
        call(author, get("/api/v1/posts/{id}", postId)).andExpect(jsonPath("$.commentCount").value(2));

        // Los comentarios de alguien con quien hay un bloqueo no se ven
        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", follower.id(), stranger.id());
        call(follower, get("/api/v1/posts/{id}/comments", postId))
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].id").value(first));

        call(follower, delete("/api/v1/posts/{p}/comments/{c}", postId, second)).andExpect(status().isForbidden());
        call(author, delete("/api/v1/posts/{p}/comments/{c}", postId, second)).andExpect(status().isNoContent());
        call(follower, delete("/api/v1/posts/{p}/comments/{c}", postId, first)).andExpect(status().isNoContent());
        call(follower, delete("/api/v1/posts/{p}/comments/{c}", postId, first)).andExpect(status().isNotFound());

        call(follower, post("/api/v1/posts/{id}/comments", postId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void repliesGoInTheThreadAndAreDeletedWithIt() throws Exception {
        String root = commentId(comment(follower, "Raíz", null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentId").isEmpty()));
        String reply = commentId(comment(author, "Respuesta", root).andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentId").value(root)));
        // Responder a una respuesta: mismo hilo
        String second = commentId(comment(stranger, "Otra", reply).andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentId").value(root)));

        call(author, get("/api/v1/posts/{id}/comments", postId))
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].id").value(root))
                .andExpect(jsonPath("$.comments[0].replyCount").value(2));
        call(author, get("/api/v1/posts/{id}", postId)).andExpect(jsonPath("$.commentCount").value(3));

        String cursor = JSON.readTree(call(author, get(REPLIES, postId, root).param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].id").value(reply))
                .andReturn()
                .getResponse()
                .getContentAsString()).get("nextCursor").asString();
        call(author, get(REPLIES, postId, root).param("cursor", cursor))
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].id").value(second))
                .andExpect(jsonPath("$.nextCursor").isEmpty());

        // Con un bloqueo no se ven, no cuentan y no se puede responder en ese hilo
        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", follower.id(), stranger.id());
        call(follower, get("/api/v1/posts/{id}/comments", postId))
                .andExpect(jsonPath("$.comments[0].replyCount").value(1));
        call(follower, get(REPLIES, postId, root)).andExpect(jsonPath("$.comments.length()").value(1));
        call(stranger, get(REPLIES, postId, root)).andExpect(status().isNotFound());
        comment(stranger, "Hola", root).andExpect(status().isNotFound());
        comment(stranger, "Hola", reply).andExpect(status().isNotFound());
        comment(author, "Hola", UUID.randomUUID().toString()).andExpect(status().isNotFound());

        call(follower, delete("/api/v1/posts/{p}/comments/{c}", postId, root)).andExpect(status().isNoContent());
        call(author, get("/api/v1/posts/{id}", postId)).andExpect(jsonPath("$.commentCount").value(0));
    }

    @Test
    void commentsAndRepliesCanBeLikedOnce() throws Exception {
        String root = commentId(comment(follower, "Raíz", null).andExpect(jsonPath("$.likeCount").value(0)));
        String reply = commentId(comment(author, "Respuesta", root));

        call(author, put(COMMENT_LIKE, postId, root)).andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.likedByMe").value(true));
        call(author, put(COMMENT_LIKE, postId, root)).andExpect(jsonPath("$.likeCount").value(1));
        call(stranger, put(COMMENT_LIKE, postId, root)).andExpect(jsonPath("$.likeCount").value(2));
        call(stranger, put(COMMENT_LIKE, postId, reply)).andExpect(jsonPath("$.likeCount").value(1));

        call(follower, get("/api/v1/posts/{id}/comments", postId))
                .andExpect(jsonPath("$.comments[0].likeCount").value(2))
                .andExpect(jsonPath("$.comments[0].likedByMe").value(false))
                .andExpect(jsonPath("$.comments[0].replyCount").value(1));
        call(stranger, get(REPLIES, postId, root))
                .andExpect(jsonPath("$.comments[0].likeCount").value(1))
                .andExpect(jsonPath("$.comments[0].likedByMe").value(true));

        call(author, delete(COMMENT_LIKE, postId, root)).andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.likedByMe").value(false));
        call(author, delete(COMMENT_LIKE, postId, root)).andExpect(jsonPath("$.likeCount").value(1));

        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", follower.id(), stranger.id());
        call(stranger, put(COMMENT_LIKE, postId, root)).andExpect(status().isNotFound());
        call(stranger, put(COMMENT_LIKE, postId, reply)).andExpect(status().isNotFound());

        call(follower, delete("/api/v1/posts/{p}/comments/{c}", postId, root)).andExpect(status().isNoContent());
        call(author, put(COMMENT_LIKE, postId, root)).andExpect(status().isNotFound());
    }

    @Test
    void commentsRepliesAndMentionsNotify() throws Exception {
        String root = commentId(comment(follower, "¡Qué bien! 🎉👨‍👩‍👧", null)
                .andExpect(jsonPath("$.body").value("¡Qué bien! 🎉👨‍👩‍👧")));
        awaitNotification(author, "post_comment", postId.toString());
        String reply = commentId(comment(author, "Gracias", root));
        awaitNotification(follower, "comment_reply", root);

        String username = jdbc.queryForObject("SELECT username::text FROM users WHERE id = ?", String.class,
                stranger.id());
        String mention = commentId(comment(follower, "Mira @" + username.toUpperCase() + ".", reply));
        awaitNotification(stranger, "mention", mention);
        call(stranger, get("/api/v1/notifications"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].entityType").value("comment"))
                .andExpect(jsonPath("$.items[0].data.postId").value(postId.toString()))
                .andExpect(jsonPath("$.items[0].data.threadId").value(root));
    }

    /** Se entregan en otro hilo después del commit. */
    private void awaitNotification(TestUser to, String type, String entityId) throws Exception {
        for (int i = 0; i < 100; i++) {
            Integer found = jdbc.queryForObject(
                    "SELECT count(*) FROM notification WHERE to_user_id = ? AND type = ? AND entity_id = ?::uuid",
                    Integer.class, to.id(), type, entityId);
            if (found == 1) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No ha llegado " + type);
    }

    private ResultActions comment(TestUser by, String body, String replyToId) throws Exception {
        String replyTo = replyToId == null ? "null" : '"' + replyToId + '"';
        return call(by, post("/api/v1/posts/{id}/comments", postId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"" + body + "\",\"replyToId\":" + replyTo + "}"));
    }

    private static String commentId(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asString();
    }

    /** Una publicación con una foto de un plan ya terminado del que {@code by} es el organizador. */
    private UUID publishedPost(TestUser by) {
        UUID eventId = jdbc.queryForObject(
                """
                        INSERT INTO event (owner_id, title, category_id, starts_at, ends_at, visibility)
                        VALUES (?, 'Cena', (SELECT min(id) FROM category), now() - interval '3 hours', now() - interval '1 hour', 'private') RETURNING id
                        """,
                UUID.class, by.id());
        createdEvents.add(eventId);
        UUID albumId = jdbc.queryForObject("INSERT INTO album (event_id) VALUES (?) RETURNING id", UUID.class,
                eventId);
        jdbc.update(
                "INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, 'owner', 'accepted')",
                eventId, by.id());
        UUID photoId = jdbc.queryForObject(
                """
                        INSERT INTO photo (album_id, uploader_id, storage_key, content_type, size_bytes, width, height,
                                           blur_hash, status, uploaded_at)
                        VALUES (?, ?, 'test/' || gen_random_uuid() || '.jpg', 'image/jpeg', 100, 10, 10, ?, 'ready', now())
                        RETURNING id
                        """,
                UUID.class, albumId, by.id(), HASH);
        // En una sola sentencia: la portada (fk_post_cover) se comprueba al cerrar la transacción
        UUID id = jdbc.queryForObject("""
                WITH p AS (
                  INSERT INTO post (author_id, event_id, title, place_name, lat, lon, cover_photo_id)
                  VALUES (?, ?, 'Cena', 'Madrid', 40.416775, -3.70379, ?)
                  RETURNING id, cover_photo_id)
                INSERT INTO post_photo (post_id, photo_id, position)
                SELECT id, cover_photo_id, 0 FROM p
                RETURNING post_id
                """, UUID.class, by.id(), eventId, photoId);
        return id;
    }

    private record TestUser(UUID id, String token) {
    }

    private TestUser user() {
        UUID id = UUID.randomUUID();
        String name = "e_" + id.toString().replace("-", "").substring(20);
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
