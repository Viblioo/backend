package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.support.IntegrationTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Endpoints del álbum por HTTP (seguridad y errores incluidos) contra PostgreSQL y el RustFS de docker-compose. */
class AlbumHttpIntegrationTest extends IntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String HASH = "LEHV6nWB2yk8pyo0adR*.7kCMdnj";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private FileStoragePort storage;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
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
        eventId = jdbc.queryForObject(
                """
                        INSERT INTO event (owner_id, title, category_id, starts_at, ends_at, visibility)
                        VALUES (?, 'Cena', (SELECT min(id) FROM category), now() - interval '1 hour', now() + interval '1 hour', 'private') RETURNING id
                        """,
                UUID.class, owner.id());
        jdbc.update("INSERT INTO album (event_id) VALUES (?)", eventId);
        jdbc.update(
                "INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, 'owner', 'accepted')",
                eventId, owner.id());
        jdbc.update(
                "INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, 'member', 'accepted')",
                eventId, friend.id());
    }

    @AfterEach
    void cleanUp() {
        jdbc.query("SELECT p.storage_key FROM photo p JOIN album a ON a.id = p.album_id WHERE a.event_id = ?",
                (rs, n) -> rs.getString(1), eventId).forEach(storage::delete);
        jdbc.update("DELETE FROM event WHERE id = ?", eventId);
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    @Test
    void uploadConfirmGalleryAndDelete() throws Exception {
        byte[] jpeg = fakeJpeg(1500);
        JsonNode ticket = body(call(friend, post("/api/v1/events/{id}/album/uploads", eventId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"files\":[{\"contentType\":\"image/jpeg\",\"sizeBytes\":" + jpeg.length
                        + ",\"capturedAt\":\"" + Instant.now() + "\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].method").value("PUT"))).get(0);
        String photoId = ticket.get("photoId").asString();

        // Antes del PUT: 409, la app reintenta
        confirm(friend, photoId).andExpect(status().isConflict());

        HttpRequest put = HttpRequest.newBuilder(URI.create(ticket.get("uploadUrl").asString()))
                .header("Content-Type", ticket.get("headers").get("Content-Type").asString())
                .PUT(HttpRequest.BodyPublishers.ofByteArray(jpeg))
                .build();
        assertThat(HTTP.send(put, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);

        confirm(friend, photoId).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(photoId))
                .andExpect(jsonPath("$.blurHash").value(HASH))
                .andExpect(jsonPath("$.mediaType").value("photo"))
                .andExpect(jsonPath("$.url").doesNotExist());
        confirm(friend, photoId).andExpect(status().isOk()); // idempotente

        call(owner, get("/api/v1/events/{id}/album", eventId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("open"))
                .andExpect(jsonPath("$.totalPhotos").value(1))
                .andExpect(jsonPath("$.photos[0].id").value(photoId))
                .andExpect(jsonPath("$.photos[0].url").isEmpty())
                .andExpect(jsonPath("$.photos[0].mediaType").value("photo"))
                .andExpect(jsonPath("$.photos[0].mine").value(false))
                .andExpect(jsonPath("$.nextCursor").isEmpty());
        call(friend, get("/api/v1/events/{id}/album", eventId))
                .andExpect(jsonPath("$.photos[0].url").isEmpty()) // ni quien la subió
                .andExpect(jsonPath("$.photos[0].mine").value(true));

        call(stranger, get("/api/v1/events/{id}/album", eventId)).andExpect(status().isForbidden());
        call(stranger, delete("/api/v1/events/{id}/album/photos/{p}", eventId, photoId))
                .andExpect(status().isForbidden());

        jdbc.update("UPDATE event SET ends_at = now() - interval '1 second' WHERE id = ?", eventId);
        call(friend, get("/api/v1/events/{id}/album", eventId))
                .andExpect(jsonPath("$.phase").value("revealed"))
                .andExpect(jsonPath("$.photos[0].url").isNotEmpty());

        call(owner, delete("/api/v1/events/{id}/album/photos/{p}", eventId, photoId))
                .andExpect(status().isNoContent());
        call(friend, get("/api/v1/events/{id}/album", eventId)).andExpect(jsonPath("$.totalPhotos").value(0));
    }

    @Test
    void invalidRequestsGetClearErrors() throws Exception {
        call(friend, post("/api/v1/events/{id}/album/uploads", eventId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"files\":[{\"contentType\":\"image/gif\",\"sizeBytes\":100,\"capturedAt\":\""
                        + Instant.now() + "\"}]}"))
                .andExpect(status().isBadRequest());
        // Sin capturedAt (p. ej. una foto de la galería) no se acepta
        call(friend, post("/api/v1/events/{id}/album/uploads", eventId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"files\":[{\"contentType\":\"image/jpeg\",\"sizeBytes\":100}]}"))
                .andExpect(status().isBadRequest());
        // Un vídeo de más de 30 s
        call(friend, post("/api/v1/events/{id}/album/uploads", eventId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"files\":[{\"contentType\":\"video/mp4\",\"sizeBytes\":1000,\"durationMs\":31000,"
                        + "\"poster\":{\"contentType\":\"image/jpeg\",\"sizeBytes\":100},\"capturedAt\":\""
                        + Instant.now() + "\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.durationMs").exists());
        call(friend, post("/api/v1/events/{id}/album/uploads", eventId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"files\":[]}"))
                .andExpect(status().isBadRequest());
        call(friend, get("/api/v1/events/{id}/album", eventId).param("cursor", "basura"))
                .andExpect(status().isBadRequest());
        confirm(friend, UUID.randomUUID().toString()).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/events/{id}/album", eventId)).andExpect(status().isUnauthorized());

        // Plan terminado: ya no se sube
        jdbc.update("UPDATE event SET ends_at = now() - interval '1 second' WHERE id = ?", eventId);
        call(friend, post("/api/v1/events/{id}/album/uploads", eventId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"files\":[{\"contentType\":\"image/jpeg\",\"sizeBytes\":100,\"capturedAt\":\""
                        + Instant.now() + "\"}]}"))
                .andExpect(status().isConflict());
    }

    @Test
    void galleryPagesWithCursor() throws Exception {
        for (int i = 0; i < 3; i++) {
            jdbc.update(
                    """
                            INSERT INTO photo (id, album_id, uploader_id, storage_key, content_type, size_bytes, width, height,
                                               blur_hash, status, uploaded_at)
                            SELECT gen_random_uuid(), a.id, ?, 'test/' || gen_random_uuid() || '.jpg', 'image/jpeg', 100, 10, 10,
                                   ?, 'ready', now() - make_interval(secs => ?)
                              FROM album a WHERE a.event_id = ?
                            """,
                    friend.id(), HASH, i, eventId);
        }
        JsonNode first = body(call(owner, get("/api/v1/events/{id}/album", eventId).param("limit", "2"))
                .andExpect(jsonPath("$.photos.length()").value(2))
                .andExpect(jsonPath("$.totalPhotos").value(3)));
        call(owner, get("/api/v1/events/{id}/album", eventId).param("limit", "2")
                .param("cursor", first.get("nextCursor").asString()))
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andExpect(jsonPath("$.nextCursor").isEmpty());
    }

    private ResultActions confirm(TestUser as, String photoId) throws Exception {
        return call(as, post("/api/v1/events/{id}/album/photos/{p}/confirm", eventId, photoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"width\":2048,\"height\":1536,\"blurHash\":\"" + HASH + "\"}"));
    }

    private record TestUser(UUID id, String token) {
    }

    private TestUser user() {
        UUID id = UUID.randomUUID();
        String name = "a_" + id.toString().replace("-", "").substring(20);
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

    private static JsonNode body(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static byte[] fakeJpeg(int size) {
        byte[] bytes = new byte[size];
        new java.util.Random(size).nextBytes(bytes);
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        return bytes;
    }
}
