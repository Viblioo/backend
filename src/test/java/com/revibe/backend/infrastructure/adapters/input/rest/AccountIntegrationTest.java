package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.infrastructure.adapters.output.security.TotpAdapter;
import com.revibe.backend.support.IntegrationTest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

/** Sesiones, cambio de email, 2FA (desactivar y respaldo) y borrado de cuenta por HTTP contra BD y Redis reales. */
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
    @Autowired
    private TotpAdapter totp;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final List<String> emails = new ArrayList<>();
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
        emails.forEach(e -> limiter.reset(RateLimit.EMAIL_REQUESTS_PER_ADDRESS, "email-change:" + e));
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

    @Test
    void emailChangesOnlyWithTheCodeSentToTheNewAddress() throws Exception {
        var ana = user("ana");
        String newEmail = tag + "_nuevo@example.com";
        emails.add(newEmail);

        call(ana.token(), post("/api/v1/users/me/email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"newEmail\":\"%s\",\"password\":\"mal\"}".formatted(newEmail)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());

        call(ana.token(), post("/api/v1/users/me/email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"newEmail\":\"%s\",\"password\":\"%s\"}".formatted(newEmail.toUpperCase(), PASSWORD)))
                .andExpect(status().isAccepted());
        var code = ArgumentCaptor.forClass(String.class);
        verify(emailSender, timeout(5000)).sendEmailChangeCode(eq(newEmail), code.capture());

        call(ana.token(), get("/api/v1/users/me")).andExpect(jsonPath("$.email").value(ana.email()));
        call(ana.token(), post("/api/v1/users/me/email/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\"}".formatted(otherCode(code.getValue()))))
                .andExpect(status().isBadRequest());
        call(ana.token(), post("/api/v1/users/me/email/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\"}".formatted(code.getValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(newEmail));

        call(ana.token(), get("/api/v1/users/me")).andExpect(jsonPath("$.email").value(newEmail));
        verify(emailSender, timeout(5000)).sendEmailChanged(eq(ana.email()), eq(newEmail));

        // Un email que ya es de otro: 409
        var luis = user("luis");
        call(luis.token(), post("/api/v1/users/me/email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"newEmail\":\"%s\",\"password\":\"%s\"}".formatted(newEmail, PASSWORD)))
                .andExpect(status().isConflict());
    }

    @Test
    void twoFactorCanBeDisabledWithABackupCodeAndCodesAreSingleUse() throws Exception {
        var ana = user("ana");
        String secret = JsonPath.read(call(ana.token(), post("/api/v1/users/me/2fa/setup"))
                .andReturn()
                .getResponse()
                .getContentAsString(), "$.secret");
        String codesJson = call(ana.token(), post("/api/v1/users/me/2fa/enable")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\"}".formatted(totp.codeAt(secret, Instant.now()))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<String> codes = JsonPath.read(codesJson, "$.backupCodes");
        assertThat(codes).hasSize(10).allMatch(c -> c.matches("[a-z2-9]{5}-[a-z2-9]{5}"));

        call(ana.token(), get("/api/v1/users/me/2fa")).andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.backupCodesRemaining").value(10));

        // Login con un código de respaldo
        String challenge = JsonPath.read(mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(ana.username(), PASSWORD)))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString(), "$.challengeToken");
        mvc.perform(post("/api/v1/auth/login/2fa").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"%s\",\"code\":\"%s\"}".formatted(challenge, codes.get(0))))
                .andExpect(status().isOk());
        call(ana.token(), get("/api/v1/users/me/2fa")).andExpect(jsonPath("$.backupCodesRemaining").value(9));

        // El mismo código ya no vale para desactivarla; otro sí
        call(ana.token(), post("/api/v1/users/me/2fa/disable").contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"%s\",\"code\":\"%s\"}".formatted(PASSWORD, codes.get(0))))
                .andExpect(status().isBadRequest());
        call(ana.token(), post("/api/v1/users/me/2fa/disable").contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"%s\",\"code\":\"%s\"}".formatted(PASSWORD, codes.get(1).toUpperCase())))
                .andExpect(status().isNoContent());

        call(ana.token(), get("/api/v1/users/me/2fa")).andExpect(jsonPath("$.enabled").value(false));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_2fa_backup_code WHERE user_id = ?", Integer.class,
                ana.id())).isZero();
    }

    @Test
    void deletingTheAccountAnonymizesItAndClosesEverySession() throws Exception {
        var ana = user("ana");
        var luis = user("luis");
        jdbc.update("""
                INSERT INTO discovery_dismissal (user_id, target_type, target_id)
                VALUES (?, 'user', ?), (?, 'event', gen_random_uuid()), (?, 'user', ?), (?, 'event', gen_random_uuid())
                """, ana.id(), luis.id(), ana.id(), luis.id(), ana.id(), luis.id());
        call(luis.token(), post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
        jdbc.update("UPDATE users SET bio = 'secreto' WHERE id = ?", ana.id());
        String otherSession = login(ana, "Tablet");

        call(ana.token(), delete("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"malmal\"}"))
                .andExpect(status().isBadRequest());
        call(ana.token(), delete("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isNoContent());

        call(ana.token(), get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        call(otherSession, get("/api/v1/users/me")).andExpect(status().isUnauthorized());
        call(luis.token(), get("/api/v1/users/{id}", ana.id())).andExpect(status().isNotFound());

        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM users WHERE id = ?", ana.id());
        assertThat(row.get("status")).isEqualTo("deleted");
        // Fuera los de ana y el de luis sobre ella; el otro de luis se queda
        assertThat(
                jdbc.queryForList("SELECT target_type FROM discovery_dismissal WHERE user_id IN (?, ?)", String.class,
                        ana.id(), luis.id()))
                .containsExactly("event");
        assertThat(row.get("bio")).isNull();
        assertThat(row.get("email").toString()).endsWith("@deleted.invalid");
        assertThat(row.get("username").toString()).startsWith("deleted_");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM follow WHERE followed_id = ?", Integer.class, ana.id()))
                .isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM graph_outbox WHERE event_type = 'USER_DELETED' AND payload->>'userId' = ?",
                Integer.class, ana.id().toString())).isEqualTo(1);

        // El username y el email quedan libres
        call(luis.token(), patch("/api/v1/users/me")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\"}".formatted(ana.username())))
                .andExpect(status().isOk());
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

    private static String otherCode(String code) {
        return "%06d".formatted((Integer.parseInt(code) + 1) % 1_000_000);
    }
}
