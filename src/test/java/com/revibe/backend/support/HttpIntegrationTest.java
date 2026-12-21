package com.revibe.backend.support;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import com.jayway.jsonpath.JsonPath;
import com.revibe.backend.application.ports.output.security.SessionPort;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Para probar endpoints con usuarios de verdad: los crea con su sesión y lo borra todo al acabar cada test. */
public abstract class HttpIntegrationTest extends IntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    protected SessionPort sessions;
    @Autowired
    protected JdbcTemplate jdbc;

    protected MockMvc mvc;
    protected final List<UUID> createdUsers = new ArrayList<>();
    private final String tag = "t" + UUID.randomUUID().toString().substring(0, 6);

    public record TestUser(UUID id, String username, String token) {
    }

    @BeforeEach
    void setUpMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void deleteUsers() {
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM report WHERE reporter_id = ?", id);
            jdbc.update("DELETE FROM event WHERE owner_id = ?", id);
        });
        createdUsers.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
    }

    protected TestUser user(String suffix) {
        return user(suffix, false);
    }

    protected TestUser user(String suffix, boolean isPrivate) {
        UUID id = UUID.randomUUID();
        String username = tag + "_" + suffix;
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status, is_private)
                VALUES (?, ?, ?, 'x', 'Nombre', DATE '2000-01-01', 'active', ?)
                """, id, username, username + "@example.com", isPrivate);
        createdUsers.add(id);
        return new TestUser(id, username, sessions.create(id));
    }

    /** Plan de mañana a pasado, con su organizador ya dentro. */
    protected UUID event(TestUser owner, String visibility) {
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

    protected void participant(UUID eventId, TestUser user, String status) {
        jdbc.update("INSERT INTO event_participant (event_id, user_id, status) VALUES (?, ?, ?)", eventId, user.id(),
                status);
    }

    protected void follow(TestUser follower, TestUser followed) {
        jdbc.update("INSERT INTO follow (follower_id, followed_id) VALUES (?, ?)", follower.id(), followed.id());
    }

    /** Se siguen mutuamente: follow en los dos sentidos y su fila en friendship. */
    protected void friends(TestUser one, TestUser other) {
        follow(one, other);
        follow(other, one);
        jdbc.update(
                "INSERT INTO friendship (user_a, user_b) VALUES (LEAST(?::uuid, ?::uuid), GREATEST(?::uuid, ?::uuid))",
                one.id(), other.id(), one.id(), other.id());
    }

    protected void block(TestUser blocker, TestUser blocked) {
        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", blocker.id(), blocked.id());
    }

    /** Foto ya subida en el álbum del plan. */
    protected UUID photo(UUID event, TestUser uploader) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO album (event_id) VALUES (?) ON CONFLICT (event_id) DO NOTHING", event);
        jdbc.update(
                """
                        INSERT INTO photo (id, album_id, uploader_id, storage_key, status, uploaded_at, blur_hash, width, height)
                        VALUES (?, (SELECT id FROM album WHERE event_id = ?), ?, ?, 'ready', now(), 'LEHV6nWB2yk8', 10, 10)
                        """,
                id, event, uploader.id(), "test/" + id);
        return id;
    }

    protected UUID postComment(TestUser author, UUID post) {
        return jdbc.queryForObject(
                "INSERT INTO post_comment (post_id, author_id, body) VALUES (?, ?, 'hola') RETURNING id", UUID.class,
                post, author.id());
    }

    /** En una sola sentencia: la clave de la portada es diferida y se comprueba al acabar la transacción. */
    protected UUID postOf(TestUser author, UUID event, UUID photo) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                WITH p AS (
                  INSERT INTO post (id, author_id, event_id, title, place_name, lat, lon, cover_photo_id)
                  VALUES (?, ?, ?, 'Título', 'Sitio', 1, 1, ?) RETURNING id, cover_photo_id)
                INSERT INTO post_photo (post_id, photo_id, position) SELECT id, cover_photo_id, 0 FROM p
                """, id, author.id(), event, photo);
        return id;
    }

    protected ResultActions call(TestUser as, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }

    protected ResultActions call(TestUser as, MockHttpServletRequestBuilder request, String json) throws Exception {
        return call(as, request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected static <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }
}
