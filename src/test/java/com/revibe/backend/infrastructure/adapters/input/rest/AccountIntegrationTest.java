package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Sesiones activas por HTTP contra BD y Redis reales. */
class AccountIntegrationTest extends IntegrationTest {

    private static final String PASSWORD = "Secreta123!";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private PasswordHasherPort hasher;
    @Autowired
    private RateLimiterPort limiter;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final String tag = "a" + UUID.randomUUID().toString().substring(0, 6);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Mockito.reset(emailSender);
    }

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            for (RateLimit limit : RateLimit.values()) {
                limiter.reset(limit, id.toString());
            }
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    @Test
    void sessionsCanBeListedAndClosed() throws Exception {
        var ana = user("ana");
        String phone = login(ana, "Pixel 8");
        String laptop = login(ana, null);

        String body = call(phone, get("/api/v1/users/me/sessions")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Map<String, Object>> list = JsonPath.read(body, "$");
        assertThat(list).filteredOn(s -> Boolean.TRUE.equals(s.get("current")))
                .hasSize(1)
                .first()
                .extracting(s -> s.get("deviceName"))
                .isEqualTo("Pixel 8");
        assertThat(body).doesNotContain(phone).doesNotContain(laptop);

        String laptopId = sessions.idOf(laptop);
        call(phone, delete("/api/v1/users/me/sessions/{id}", laptopId)).andExpect(status().isNoContent());
        call(laptop, get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        call(phone, delete("/api/v1/users/me/sessions/{id}", laptopId)).andExpect(status().isNotFound());

        call(phone, delete("/api/v1/users/me/sessions")).andExpect(status().isNoContent());
        call(phone, get("/api/v1/users/me/sessions")).andExpect(jsonPath("$.length()").value(1));
        call(ana.token(), get("/api/v1/users/me")).andExpect(status().isUnauthorized());
    }

    private record TestUser(UUID id, String username, String email, String token) {
    }

    private TestUser user(String suffix) {
        UUID id = UUID.randomUUID();
        String username = tag + "_" + suffix;
        String email = username + "@example.com";
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, ?, ?, 'Nombre', DATE '2000-01-01', 'active')
                """, id, username, email, hasher.hash(PASSWORD));
        createdUsers.add(id);
        return new TestUser(id, username, email, sessions.create(id));
    }

    private String login(TestUser user, String deviceName) throws Exception {
        var request = post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(user.username(), PASSWORD));
        if (deviceName != null) {
            request.header("X-Device-Name", deviceName);
        }
        return JsonPath.read(mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(), "$.token");
    }

    private ResultActions call(String token, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
