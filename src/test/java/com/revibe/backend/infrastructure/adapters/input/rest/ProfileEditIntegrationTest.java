package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

/** PATCH /users/me, avatar (sin subir de verdad) y listas de seguidores por HTTP contra la BD real. */
class ProfileEditIntegrationTest extends IntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final String tag = "e" + UUID.randomUUID().toString().substring(0, 6);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM follow_request WHERE sender_id = ? OR receiver_id = ?", id, id);
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    @Test
    void meShowsProfileFields() throws Exception {
        var ana = user("ana", true);
        jdbc.update("UPDATE users SET bio = 'hola' WHERE id = ?", ana.id());

        call(ana, get("/api/v1/users/me")).andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("hola"))
                .andExpect(jsonPath("$.isPrivate").value(true))
                .andExpect(jsonPath("$.avatarUrl").isEmpty())
                .andExpect(jsonPath("$.birthDate").value("2000-01-01"))
                .andExpect(jsonPath("$.nextUsernameChangeAt").isEmpty());
    }

    @Test
    void patchChangesOnlyWhatComesAndUsernameOnceInFourteenDays() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);

        call(ana, patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bio\":\" me gusta salir \",\"lastName\":\"Gil\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("me gusta salir"))
                .andExpect(jsonPath("$.lastName").value("Gil"))
                .andExpect(jsonPath("$.firstName").value("Nombre"));

        call(ana, patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + luis.username().toUpperCase() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.field").value("username"));

        String newName = tag + "_nuevo";
        call(ana, patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + newName + "\",\"lastName\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(newName))
                .andExpect(jsonPath("$.lastName").isEmpty())
                .andExpect(jsonPath("$.nextUsernameChangeAt").isNotEmpty());

        call(ana, patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + tag + "_otro\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.nextChangeAt").isNotEmpty());

        call(ana, patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists());
    }

    @Test
    void avatarUploadGivesKeyInOwnFolderAndRejectsOthers() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);

        call(ana, post("/api/v1/users/me/avatar/upload").contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"image/jpeg\",\"sizeBytes\":1000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value(org.hamcrest.Matchers.startsWith("avatars/" + ana.id() + "/")))
                .andExpect(jsonPath("$.method").value("PUT"))
                .andExpect(jsonPath("$.uploadUrl").isNotEmpty());

        call(ana, post("/api/v1/users/me/avatar/upload").contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"image/gif\",\"sizeBytes\":1000}"))
                .andExpect(status().isBadRequest());

        call(ana, put("/api/v1/users/me/avatar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"key\":\"avatars/" + luis.id() + "/robada.jpg\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void followersAndFollowingListsWithPrivacy() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);
        var eva = user("eva", true);
        var pepe = user("pepe", false);
        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
        call(pepe, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
        call(luis, post("/api/v1/users/{id}/follow", pepe.id())).andExpect(status().isOk());

        // Pepe es el más reciente: sale primero. Luis ve que ya sigue a Pepe.
        call(luis, get("/api/v1/users/{id}/followers", ana.id()).param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].user.id").value(pepe.id().toString()))
                .andExpect(jsonPath("$.items[0].followedByMe").value(true))
                .andExpect(jsonPath("$.nextCursor").isNotEmpty());

        String cursor = com.jayway.jsonpath.JsonPath.read(call(luis, get("/api/v1/users/{id}/followers", ana.id())
                .param("limit", "1")).andReturn().getResponse().getContentAsString(), "$.nextCursor");
        call(luis, get("/api/v1/users/{id}/followers", ana.id()).param("limit", "1").param("cursor", cursor))
                .andExpect(jsonPath("$.items[0].user.id").value(luis.id().toString()))
                .andExpect(jsonPath("$.items[0].isMe").value(true))
                .andExpect(jsonPath("$.nextCursor").isEmpty());

        call(ana, get("/api/v1/users/me/following")).andExpect(jsonPath("$.items.length()").value(0));
        call(luis, get("/api/v1/users/me/following")).andExpect(jsonPath("$.items.length()").value(2));

        // Cuenta privada que no sigue: 403. Ella misma sí.
        call(ana, get("/api/v1/users/{id}/followers", eva.id())).andExpect(status().isForbidden());
        call(eva, get("/api/v1/users/{id}/followers", eva.id())).andExpect(status().isOk());

        // Con bloqueo, quien bloquea desaparece de la lista
        call(pepe, post("/api/v1/users/{id}/block", luis.id())).andExpect(status().isNoContent());
        call(luis, get("/api/v1/users/{id}/followers", ana.id())).andExpect(jsonPath("$.items.length()").value(1));
        call(luis, get("/api/v1/users/{id}/followers", pepe.id())).andExpect(status().isNotFound());

        call(ana, get("/api/v1/users/{id}/followers", ana.id()).param("cursor", "basura"))
                .andExpect(status().isBadRequest());
    }

    private record TestUser(UUID id, String username, String token) {
    }

    private TestUser user(String suffix, boolean isPrivate) {
        UUID id = UUID.randomUUID();
        String username = tag + "_" + suffix;
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status, is_private)
                VALUES (?, ?, ?, 'x', 'Nombre', DATE '2000-01-01', 'active', ?)
                """, id, username, username + "@example.com", isPrivate);
        createdUsers.add(id);
        return new TestUser(id, username, sessions.create(id));
    }

    private ResultActions call(TestUser as, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }
}
