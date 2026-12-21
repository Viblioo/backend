package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.domain.model.User;
import com.revibe.backend.domain.model.UserStatus;
import com.revibe.backend.infrastructure.adapters.output.persistence.postgres.repository.UserJpaRepository;
import com.revibe.backend.infrastructure.adapters.output.security.TotpAdapter;
import com.revibe.backend.support.IntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Flujos completos por HTTP (seguridad incluida) contra la BD y el Redis reales. Cada test usa un usuario y una IP
 * aleatorios y lo borra todo al acabar.
 */
class AuthFlowIntegrationTest extends IntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PASSWORD = "Secreta123!";
    private static final String NEW_PASSWORD = "OtraClave456!";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepositoryPort users;
    @Autowired
    private UserJpaRepository userJpa;
    @Autowired
    private PasswordHasherPort hasher;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private RateLimiterPort limiter;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TotpAdapter totp;

    private MockMvc mvc;
    private String ip;
    private String username;
    private String email;
    private final List<UUID> createdUsers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Mockito.reset(emailSender);
        var random = ThreadLocalRandom.current();
        ip = "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(1, 255));
        String suffix = HexFormat.of().formatHex(UUID.randomUUID().toString().getBytes()).substring(0, 10);
        username = "t_" + suffix;
        email = suffix + "@example.com";
    }

    @AfterEach
    void cleanUp() {
        for (UUID id : createdUsers) {
            sessions.revokeAll(id);
            limiter.reset(RateLimit.LOGIN_FAILURES_PER_ACCOUNT, id.toString());
            limiter.reset(RateLimit.CHANGE_PASSWORD_FAILURES_PER_USER, id.toString());
            limiter.reset(RateLimit.TWO_FACTOR_FAILURES_PER_USER, id.toString());
            jdbc.update("DELETE FROM graph_outbox WHERE payload->>'userId' = ?", id.toString());
            userJpa.deleteById(id);
        }
        limiter.reset(RateLimit.LOGIN_FAILURES_PER_IP, ip);
        limiter.reset(RateLimit.REGISTER_PER_IP, ip);
        limiter.reset(RateLimit.EMAIL_REQUESTS_PER_IP, ip);
        limiter.reset(RateLimit.EMAIL_REQUESTS_PER_ADDRESS, "activation:" + email);
        limiter.reset(RateLimit.EMAIL_REQUESTS_PER_ADDRESS, "reset:" + email);
    }

    // ---------------------------------------------------------------- tests

    @Test
    void registerResendActivateAndLogIn() throws Exception {
        perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"%s","email":"%s","password":"%s","firstName":"Test","birthDate":"2000-05-14"}
                """.formatted(username, email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("pending"));
        var userId = users.findByUsername(username).orElseThrow().getId();
        createdUsers.add(userId);
        verify(emailSender, timeout(5000)).sendActivation(eq(email), anyString());

        // Sin activar: 403 con status pending
        login(username, PASSWORD).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value("pending"));

        // Reenviar: llega un segundo email con otro código
        perform(post("/api/v1/auth/activation/resend").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(email)))
                .andExpect(status().isAccepted());
        var codes = ArgumentCaptor.forClass(String.class);
        verify(emailSender, timeout(5000).times(2)).sendActivation(eq(email), codes.capture());
        String code = codes.getAllValues().getLast();

        perform(get("/api/v1/auth/activate").param("code", code))
                .andExpect(status().isSeeOther())
                .andExpect(header().string(HttpHeaders.LOCATION, "/activation/success.html"));
        // Un segundo clic (o el del usuario después del escáner de su correo) también acaba en la página de éxito
        perform(get("/api/v1/auth/activate").param("code", code))
                .andExpect(status().isSeeOther())
                .andExpect(header().string(HttpHeaders.LOCATION, "/activation/success.html"));
        // El primer código, que sigue sin caducar, también
        perform(get("/api/v1/auth/activate").param("code", codes.getAllValues().getFirst()))
                .andExpect(header().string(HttpHeaders.LOCATION, "/activation/success.html"));
        perform(get("/api/v1/auth/activate").param("code", "inventado"))
                .andExpect(header().string(HttpHeaders.LOCATION, "/activation/error.html"));

        assertThat(users.findById(userId).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
        Integer outboxRows = jdbc.queryForObject(
                "SELECT count(*) FROM graph_outbox WHERE payload->>'userId' = ?", Integer.class, userId.toString());
        assertThat(outboxRows).isEqualTo(1);

        login(username, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void loginMeAndLogout() throws Exception {
        activeUser();

        String byUsername = token(login(username, PASSWORD));
        String byEmail = token(login(email.toUpperCase(), PASSWORD));

        perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + byUsername))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        perform(post("/api/v1/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + byUsername))
                .andExpect(status().isNoContent());

        me(byUsername).andExpect(status().isUnauthorized());
        me(byEmail).andExpect(status().isOk()); // la otra sesión sigue abierta
        perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIs401AndAfterFiveFailuresEvenTheRightOneIs429() throws Exception {
        activeUser();

        for (int i = 0; i < RateLimit.LOGIN_FAILURES_PER_ACCOUNT.maxAttempts(); i++) {
            login(username, "mala-" + i).andExpect(status().isUnauthorized());
        }

        login(username, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.retryAfterSeconds").isNumber());
        // Entrar con el email cuenta para el mismo bloqueo
        login(email, PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void changePasswordKeepsThisSessionAndClosesTheOthers() throws Exception {
        activeUser();
        String current = token(login(username, PASSWORD));
        String otherDevice = token(login(username, PASSWORD));

        changePassword(current, "incorrecta", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").exists());

        changePassword(current, PASSWORD, NEW_PASSWORD).andExpect(status().isNoContent());

        me(current).andExpect(status().isOk());
        me(otherDevice).andExpect(status().isUnauthorized());
        login(username, PASSWORD).andExpect(status().isUnauthorized());
        login(username, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void passwordResetWithTheEmailedCodeClosesAllSessions() throws Exception {
        activeUser();
        String session = token(login(username, PASSWORD));

        requestReset(email).andExpect(status().isAccepted());
        var captured = ArgumentCaptor.forClass(String.class);
        verify(emailSender, timeout(5000)).sendPasswordReset(eq(email), captured.capture());
        String code = captured.getValue();
        String wrongCode = code.equals("000000") ? "111111" : "000000";

        confirmReset(wrongCode, NEW_PASSWORD).andExpect(status().isBadRequest());
        confirmReset(code, NEW_PASSWORD).andExpect(status().isNoContent());
        confirmReset(code, NEW_PASSWORD).andExpect(status().isBadRequest()); // ya usado

        me(session).andExpect(status().isUnauthorized());
        login(username, PASSWORD).andExpect(status().isUnauthorized());
        login(username, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void passwordResetForUnknownEmailLooksTheSameButSendsNothing() throws Exception {
        requestReset("nadie-" + email).andExpect(status().isAccepted());

        verify(emailSender, after(1000).never()).sendPasswordReset(anyString(), anyString());
        limiter.reset(RateLimit.EMAIL_REQUESTS_PER_ADDRESS, "reset:nadie-" + email);
    }

    @Test
    void protectedEndpointsNeedAValidToken() throws Exception {
        me("token-inventado").andExpect(status().isUnauthorized());
        perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
        perform(get("/api/v1/users/me/settings")).andExpect(status().isUnauthorized());
        perform(post("/api/v1/users/me/2fa/setup")).andExpect(status().isUnauthorized());
    }

    @Test
    void settingsStartWithDefaultsAndPatchOnlyChangesWhatComes() throws Exception {
        activeUser();
        String session = token(login(username, PASSWORD));

        perform(get("/api/v1/users/me/settings").header(HttpHeaders.AUTHORIZATION, "Bearer " + session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("es"))
                .andExpect(jsonPath("$.notificationPrefs").isEmpty())
                .andExpect(jsonPath("$.twoFactorEnabled").value(false));

        patchSettings(session, "{\"language\":\"en\",\"notificationPrefs\":{\"chat\":false,\"expenses\":true}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("en"));
        patchSettings(session, "{\"notificationPrefs\":{\"expenses\":false}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("en"))
                .andExpect(jsonPath("$.notificationPrefs.chat").value(false))
                .andExpect(jsonPath("$.notificationPrefs.expenses").value(false));

        patchSettings(session, "{\"language\":\"español\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.language").exists());
    }

    @Test
    void enableTwoFactorThenLoginAsksForTheCode() throws Exception {
        activeUser();
        String session = token(login(username, PASSWORD));

        // Sin setup no hay nada que activar
        enableTwoFactor(session, "123456").andExpect(status().isConflict());

        String secret = field(perform(post("/api/v1/users/me/2fa/setup")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.otpauthUri").value(org.hamcrest.Matchers.startsWith("otpauth://totp/"))),
                "secret");
        // A medias: el login aún no pide código
        login(username, PASSWORD).andExpect(status().isOk());

        enableTwoFactor(session, wrongCode(secret))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.code").exists());
        String enableCode = totp.codeAt(secret, Instant.now());
        enableTwoFactor(session, enableCode).andExpect(status().isOk())
                .andExpect(jsonPath("$.backupCodes.length()").value(10));
        enableTwoFactor(session, enableCode).andExpect(status().isConflict());

        // Activada: 202 con challengeToken y sin sesión
        String challenge = field(login(username, PASSWORD)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.twoFactorRequired").value(true))
                .andExpect(jsonPath("$.token").doesNotExist()), "challengeToken");
        me(challenge).andExpect(status().isUnauthorized()); // el challenge no es una sesión

        loginTwoFactor(challenge, wrongCode(secret)).andExpect(status().isUnauthorized());
        loginTwoFactor(challenge, enableCode).andExpect(status().isUnauthorized()); // código ya gastado

        String newSession = token(loginTwoFactor(challenge, totp.codeAt(secret, Instant.now().plusSeconds(30))));
        me(newSession).andExpect(status().isOk());
        // El challenge es de un solo uso
        loginTwoFactor(challenge, totp.codeAt(secret, Instant.now().minusSeconds(30)))
                .andExpect(status().isUnauthorized());

        perform(get("/api/v1/users/me/settings").header(HttpHeaders.AUTHORIZATION, "Bearer " + newSession))
                .andExpect(jsonPath("$.twoFactorEnabled").value(true));
        // El secreto se guarda cifrado
        byte[] stored = jdbc.queryForObject("SELECT secret_enc FROM user_2fa WHERE user_id = ?", byte[].class,
                createdUsers.getFirst());
        assertThat(new String(stored, java.nio.charset.StandardCharsets.ISO_8859_1)).doesNotContain(secret);
    }

    // ---------------------------------------------------------------- helpers

    /** Todas las peticiones salen desde la IP aleatoria del test, para no tocar los contadores de 127.0.0.1. */
    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(r -> {
            r.setRemoteAddr(ip);
            return r;
        }));
    }

    private void activeUser() {
        var saved = users.save(new User(null, username, email, hasher.hash(PASSWORD), "Test", null,
                LocalDate.of(2000, 5, 14), UserStatus.ACTIVE, null));
        createdUsers.add(saved.getId());
    }

    private ResultActions login(String login, String password) throws Exception {
        return perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(login, password)));
    }

    private ResultActions me(String token) throws Exception {
        return perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions changePassword(String token, String current, String newPassword) throws Exception {
        return perform(post("/api/v1/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, newPassword)));
    }

    private ResultActions requestReset(String address) throws Exception {
        return perform(post("/api/v1/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(address)));
    }

    private ResultActions confirmReset(String code, String newPassword) throws Exception {
        return perform(post("/api/v1/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"%s\"}"
                        .formatted(email, code, newPassword)));
    }

    private ResultActions patchSettings(String token, String body) throws Exception {
        return perform(patch("/api/v1/users/me/settings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions enableTwoFactor(String token, String code) throws Exception {
        return perform(post("/api/v1/users/me/2fa/enable")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\"}".formatted(code)));
    }

    private ResultActions loginTwoFactor(String challenge, String code) throws Exception {
        return perform(post("/api/v1/auth/login/2fa").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"%s\",\"code\":\"%s\"}".formatted(challenge, code)));
    }

    /** Un código que no vale ahora ni en los intervalos vecinos. */
    private String wrongCode(String secret) {
        var now = Instant.now();
        var valid = Set.of(totp.codeAt(secret, now.minusSeconds(60)), totp.codeAt(secret, now.minusSeconds(30)),
                totp.codeAt(secret, now), totp.codeAt(secret, now.plusSeconds(30)),
                totp.codeAt(secret, now.plusSeconds(60)));
        for (int i = 0;; i++) {
            String candidate = "%06d".formatted(i);
            if (!valid.contains(candidate)) {
                return candidate;
            }
        }
    }

    private static String token(ResultActions login) throws Exception {
        return field(login.andExpect(status().isOk()), "token");
    }

    @SuppressWarnings("unchecked")
    private static String field(ResultActions response, String name) throws Exception {
        String body = response.andReturn().getResponse().getContentAsString();
        return (String) JSON.readValue(body, Map.class).get(name);
    }
}
