package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import tools.jackson.databind.json.JsonMapper;

/** Crear, editar y borrar publicaciones por HTTP contra el PostgreSQL de docker-compose. */
class PostHttpIntegrationTest extends IntegrationTest {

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
    private TestUser owner;
    private TestUser friend;
    private TestUser stranger;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        owner = user();
        friend = user();
        stranger = user();
        eventId = endedEvent(owner, friend);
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
    void createEditAndDelete() throws Exception {
        UUID a = photo(eventId, owner);
        UUID b = photo(eventId, friend); // de otro participante: el álbum es de todos
        UUID c = photo(eventId, friend);

        String postId = JSON.readTree(call(friend, post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON)
                .content(createBody(eventId, List.of(b, a), a)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author.id").value(friend.id().toString()))
                .andExpect(jsonPath("$.eventId").value(eventId.toString()))
                .andExpect(jsonPath("$.title").value("Cena"))
                .andExpect(jsonPath("$.description").value("Qué noche 🎉"))
                .andExpect(jsonPath("$.photos.length()").value(2))
                .andExpect(jsonPath("$.photos[0].id").value(b.toString()))
                .andExpect(jsonPath("$.cover.id").value(a.toString()))
                .andExpect(jsonPath("$.cover.url").isNotEmpty())
                .andExpect(jsonPath("$.cover.mediaType").value("photo"))
                .andExpect(jsonPath("$.cover.posterUrl").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString()).get("id").asString();

        call(owner, patch("/api/v1/posts/{id}", postId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Otro\"}"))
                .andExpect(status().isForbidden());

        call(friend, patch("/api/v1/posts/{id}", postId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\" Cena de Navidad \",\"photoIds\":[\"" + c + "\",\"" + b
                        + "\"],\"coverPhotoId\":\""
                        + c + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cena de Navidad"))
                .andExpect(jsonPath("$.description").value("Qué noche 🎉"))
                .andExpect(jsonPath("$.placeName").value("Madrid"))
                .andExpect(jsonPath("$.photos[0].id").value(c.toString()))
                .andExpect(jsonPath("$.photos[1].id").value(b.toString()))
                .andExpect(jsonPath("$.cover.id").value(c.toString()));
        assertThat(jdbc.queryForList("SELECT photo_id FROM post_photo WHERE post_id = ?::uuid ORDER BY position",
                UUID.class, postId)).containsExactly(c, b);

        call(friend, patch("/api/v1/posts/{id}", postId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"description\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cena de Navidad"))
                .andExpect(jsonPath("$.description").doesNotExist());

        call(owner, delete("/api/v1/posts/{id}", postId)).andExpect(status().isForbidden());
        call(friend, delete("/api/v1/posts/{id}", postId)).andExpect(status().isNoContent());
        call(friend, delete("/api/v1/posts/{id}", postId)).andExpect(status().isNotFound());
        // Las fotos siguen en el álbum
        assertThat(jdbc.queryForObject("SELECT count(*) FROM photo WHERE id IN (?, ?, ?) AND status = 'ready'",
                Integer.class, a, b, c)).isEqualTo(3);
    }

    @Test
    void photosMustComeFromThatEventsRevealedAlbum() throws Exception {
        UUID mine = photo(eventId, owner);
        UUID otherEvent = endedEvent(owner);
        UUID foreign = photo(otherEvent, owner);

        call(owner, post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON)
                .content(createBody(eventId, List.of(mine, foreign), mine)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.photoIds").exists());
        call(owner, post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON)
                .content(createBody(eventId, List.of(mine), foreign)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.coverPhotoId").exists());
        call(stranger, post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON)
                .content(createBody(eventId, List.of(mine), mine)))
                .andExpect(status().isForbidden());

        jdbc.update("UPDATE event SET ends_at = now() + interval '1 hour' WHERE id = ?", eventId);
        call(owner, post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON)
                .content(createBody(eventId, List.of(mine), mine)))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON)
                .content(createBody(eventId, List.of(mine), mine)))
                .andExpect(status().isUnauthorized());
    }

    private static String createBody(UUID eventId, List<UUID> photoIds, UUID cover) {
        String ids = String.join(",", photoIds.stream().map(id -> "\"" + id + "\"").toList());
        return """
                {"eventId":"%s","title":"Cena","description":"Qué noche 🎉","placeName":"Madrid","lat":40.416775,"lon":-3.70379,
                 "photoIds":[%s],"coverPhotoId":"%s"}
                """
                .formatted(eventId, ids, cover);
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

    private UUID photo(UUID eventId, TestUser uploader) {
        return jdbc.queryForObject(
                """
                        INSERT INTO photo (id, album_id, uploader_id, storage_key, content_type, size_bytes, width, height,
                                           blur_hash, status, uploaded_at)
                        SELECT gen_random_uuid(), a.id, ?, 'test/' || gen_random_uuid() || '.jpg', 'image/jpeg', 100, 10, 10,
                               ?, 'ready', now()
                          FROM album a WHERE a.event_id = ?
                        RETURNING id
                        """,
                UUID.class, uploader.id(), HASH, eventId);
    }

    private record TestUser(UUID id, String token) {
    }

    private TestUser user() {
        UUID id = UUID.randomUUID();
        String name = "p_" + id.toString().replace("-", "").substring(20);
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
