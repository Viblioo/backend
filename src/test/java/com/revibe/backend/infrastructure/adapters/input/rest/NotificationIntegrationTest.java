package com.revibe.backend.infrastructure.adapters.input.rest;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.output.notification.PushResult;
import com.revibe.backend.application.ports.output.security.SessionPort;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import com.revibe.backend.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

/** Dispositivos, actividad y push por HTTP contra la BD real. El envío por Firebase está simulado. */
class NotificationIntegrationTest extends IntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SessionPort sessions;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ApplicationEventPublisher events;
    @Autowired
    private TransactionTemplate tx;

    private MockMvc mvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final String tag = "n" + UUID.randomUUID().toString().substring(0, 6);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> {
            sessions.revokeAll(id);
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM event WHERE owner_id = ?", id);
        });
        createdUsers.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
    }

    @Test
    void followsAndRequestsReachTheActivity() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", true);

        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
        awaitUnread(ana, 1);
        call(ana, get("/api/v1/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].type").value("follow"))
                .andExpect(jsonPath("$.items[0].actor.id").value(luis.id().toString()))
                .andExpect(jsonPath("$.items[0].actor.username").value(luis.username()))
                .andExpect(jsonPath("$.items[0].entityType").value("user"))
                .andExpect(jsonPath("$.items[0].read").value(false));

        // Luis es privado: recibe la solicitud y, al aceptarla con el requestId del aviso, Ana recibe la respuesta
        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isOk());
        awaitUnread(luis, 1);
        String requestId = JsonPath.read(body(call(luis, get("/api/v1/notifications"))), "$.items[0].data.requestId");
        call(luis, post("/api/v1/follow-requests/{id}/accept", requestId)).andExpect(status().isOk());
        awaitUnread(ana, 2);
        call(ana, get("/api/v1/notifications"))
                .andExpect(jsonPath("$.items[0].type").value("follow_accepted"));

        call(ana, post("/api/v1/notifications/read")).andExpect(status().isNoContent());
        call(ana, get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.count").value(0));
        call(ana, get("/api/v1/notifications")).andExpect(jsonPath("$.items[0].read").value(true));
    }

    @Test
    void repeatedUnreadOnesAreGroupedAndPaginated() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);
        var eva = user("eva", false);
        UUID photo = UUID.randomUUID();

        like(ana, luis, photo);
        awaitActors(ana, photo, 1);
        like(ana, eva, photo);
        awaitActors(ana, photo, 2);
        like(ana, eva, UUID.randomUUID());
        awaitUnread(ana, 2);

        var first = call(ana, get("/api/v1/notifications").param("limit", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].actorCount").value(1));
        String cursor = JsonPath.read(body(first), "$.nextCursor");
        call(ana, get("/api/v1/notifications").param("limit", "1").param("cursor", cursor))
                .andExpect(jsonPath("$.items[0].entityId").value(photo.toString()))
                .andExpect(jsonPath("$.items[0].actorCount").value(2))
                .andExpect(jsonPath("$.items[0].actor.id").value(eva.id().toString()))
                .andExpect(jsonPath("$.nextCursor").isEmpty());

        // Ya leída: el siguiente me gusta es una notificación nueva
        call(ana, post("/api/v1/notifications/read")).andExpect(status().isNoContent());
        like(ana, luis, photo);
        awaitUnread(ana, 1);
        call(ana, get("/api/v1/notifications")).andExpect(jsonPath("$.items.length()").value(3));

        // Con bloqueo desaparecen las de esa persona
        call(ana, post("/api/v1/users/{id}/block", luis.id())).andExpect(status().isNoContent());
        call(ana, get("/api/v1/notifications")).andExpect(jsonPath("$.items.length()").value(2));
        call(ana, get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.count").value(0));

        call(ana, get("/api/v1/notifications").param("cursor", "basura")).andExpect(status().isBadRequest());
    }

    @Test
    void tappingOneMarksOnlyThatOneAsRead() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);
        var eva = user("eva", false);
        UUID photo = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        like(ana, luis, other);
        awaitActors(ana, other, 1);
        like(ana, luis, photo);
        awaitActors(ana, photo, 1);
        like(ana, eva, photo);
        awaitActors(ana, photo, 2);
        UUID id = jdbc.queryForObject("SELECT id FROM notification WHERE to_user_id = ? AND entity_id = ?", UUID.class,
                ana.id(), photo);

        // La de otro da 404, igual que una que no existe, y sigue sin leer
        call(luis, post("/api/v1/notifications/{id}/read", id)).andExpect(status().isNotFound());
        call(ana, post("/api/v1/notifications/{id}/read", UUID.randomUUID())).andExpect(status().isNotFound());
        call(ana, get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.count").value(2));

        // El grupo entero se lee de una vez; la otra no cambia
        call(ana, post("/api/v1/notifications/{id}/read", id)).andExpect(status().isNoContent());
        call(ana, get("/api/v1/notifications"))
                .andExpect(jsonPath("$.items[0].id").value(id.toString()))
                .andExpect(jsonPath("$.items[0].read").value(true))
                .andExpect(jsonPath("$.items[1].read").value(false));
        call(ana, get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.count").value(1));

        // Repetirlo no cambia la fecha de lectura
        String readAt = "SELECT read_at::text FROM notification WHERE id = ?";
        String before = jdbc.queryForObject(readAt, String.class, id);
        call(ana, post("/api/v1/notifications/{id}/read", id)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(readAt, String.class, id)).isEqualTo(before);
    }

    @Test
    void simultaneousOnesEndUpInTheSameRow() {
        var ana = user("ana", false);
        UUID photo = UUID.randomUUID();
        for (int i = 0; i < 8; i++) {
            like(ana, user("f" + i, false), photo);
        }

        awaitActors(ana, photo, 8);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE to_user_id = ?", Integer.class,
                ana.id())).isEqualTo(1);
    }

    @Test
    void nothingIsNotifiedIfTheTransactionRollsBack() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);

        tx.executeWithoutResult(status -> {
            events.publishEvent(NotificationRequest.fromUser(NotificationType.FOLLOW, ana.id(), luis.id()));
            status.setRollbackOnly();
        });

        Thread.sleep(500);
        call(ana, get("/api/v1/notifications")).andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void pushGoesToTheDevicesAndRespectsPreferences() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);
        var eva = user("eva", false);
        String token = tag + ":token_ana";
        register(ana, token).andExpect(status().isNoContent());
        when(pushSender.send(any(), any())).thenAnswer(inv -> inv.<List<String>>getArgument(0)
                .stream()
                .map(t -> new PushResult(t, PushResult.Status.SENT))
                .toList());

        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
        verify(pushSender, timeout(5000)).send(eq(List.of(token)),
                argThat(m -> m.body().equals(luis.username() + " ha empezado a seguirte")));

        // Con el tipo desactivado no hay push, pero sí sale en la actividad
        call(ana, patch("/api/v1/users/me/settings").contentType(MediaType.APPLICATION_JSON)
                .content("{\"notificationPrefs\":{\"follow\":false}}")).andExpect(status().isOk());
        call(eva, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
        awaitUnread(ana, 2);
        verify(pushSender, after(500).never()).send(any(), argThat(m -> m.body().startsWith(eva.username())));
    }

    @Test
    void invalidTokensAreDeletedAndOthersAreMarked() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);
        String gone = tag + ":gone";
        String down = tag + ":down";
        register(ana, gone);
        register(ana, down);
        when(pushSender.send(any(), any())).thenReturn(List.of(
                new PushResult(gone, PushResult.Status.INVALID_TOKEN),
                new PushResult(down, PushResult.Status.FAILED)));

        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());

        await().atMost(5, SECONDS)
                .untilAsserted(() -> assertThat(jdbc.queryForList(
                        "SELECT push_token FROM user_devices WHERE user_id = ? AND last_error_at IS NOT NULL",
                        String.class,
                        ana.id())).containsExactly(down));
        assertThat(tokensOf(ana)).containsExactly(down);
    }

    @Test
    void devicesAreUpsertedReassignedAndRemoved() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);
        String token = tag + ":APA91b-x_y";

        register(ana, token).andExpect(status().isNoContent());
        register(ana, token).andExpect(status().isNoContent());
        assertThat(tokensOf(ana)).containsExactly(token);

        register(luis, token).andExpect(status().isNoContent());
        assertThat(tokensOf(ana)).isEmpty();
        assertThat(tokensOf(luis)).containsExactly(token);

        // El de otro no se puede quitar
        call(ana, delete("/api/v1/users/me/devices/{token}", token)).andExpect(status().isNoContent());
        assertThat(tokensOf(luis)).containsExactly(token);
        call(luis, delete("/api/v1/users/me/devices/{token}", token)).andExpect(status().isNoContent());
        assertThat(tokensOf(luis)).isEmpty();

        call(ana, put("/api/v1/users/me/devices").contentType(MediaType.APPLICATION_JSON)
                .content("{\"platform\":\"windows\",\"pushToken\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.platform").exists())
                .andExpect(jsonPath("$.errors.pushToken").exists());
    }

    @Test
    void invitationsNotifyAndChatOnlyPushesToWhoHasNotMutedIt() throws Exception {
        var ana = user("ana", false);
        var luis = user("luis", false);
        var eva = user("eva", false);
        call(ana, post("/api/v1/users/{id}/follow", luis.id())).andExpect(status().isOk());
        call(luis, post("/api/v1/users/{id}/follow", ana.id())).andExpect(status().isOk());
        awaitUnread(ana, 1);
        awaitUnread(luis, 1);
        UUID event = event(ana);

        call(ana, post("/api/v1/events/{id}/participants/invitations", event).contentType(MediaType.APPLICATION_JSON)
                .content("{\"userIds\":[\"" + luis.id() + "\"]}")).andExpect(status().isOk());
        awaitUnread(luis, 2);
        call(luis, get("/api/v1/notifications"))
                .andExpect(jsonPath("$.items[0].type").value("event_invite"))
                .andExpect(jsonPath("$.items[0].entityId").value(event.toString()))
                .andExpect(jsonPath("$.items[0].data.eventTitle").value("Rooftop"));

        jdbc.update("UPDATE event_participant SET status = 'accepted' WHERE user_id = ?", luis.id());
        jdbc.update("""
                INSERT INTO event_participant (event_id, user_id, status, chat_muted_until)
                VALUES (?, ?, 'accepted', now() + interval '1 hour')
                """, event, eva.id());
        String token = tag + ":luis";
        register(luis, token);
        register(eva, tag + ":eva");
        register(ana, tag + ":ana");

        call(ana, post("/api/v1/events/{id}/messages", event).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"¿A qué hora?\",\"clientMessageId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().is2xxSuccessful());

        verify(pushSender, timeout(5000)).send(eq(List.of(token)), argThat(m -> m.title().equals("Rooftop")
                && m.body().equals(ana.username() + ": ¿A qué hora?")));
        call(luis, get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.count").value(2));
    }

    private void like(TestUser to, TestUser from, UUID photo) {
        tx.executeWithoutResult(status -> events.publishEvent(NotificationRequest.of(NotificationType.PHOTO_LIKE,
                to.id(), from.id(), NotificationEntityType.PHOTO, photo)));
    }

    private void awaitUnread(TestUser user, int expected) {
        await().atMost(5, SECONDS)
                .untilAsserted(() -> call(user, get("/api/v1/notifications/unread-count"))
                        .andExpect(jsonPath("$.count").value(expected)));
    }

    private void awaitActors(TestUser user, UUID entityId, int expected) {
        await().atMost(5, SECONDS)
                .untilAsserted(() -> assertThat(jdbc.queryForList(
                        "SELECT cardinality(actor_ids) FROM notification WHERE to_user_id = ? AND entity_id = ?",
                        Integer.class, user.id(), entityId)).containsExactly(expected));
    }

    private List<String> tokensOf(TestUser user) {
        return jdbc.queryForList("SELECT push_token FROM user_devices WHERE user_id = ?", String.class, user.id());
    }

    private ResultActions register(TestUser user, String token) throws Exception {
        return call(user, put("/api/v1/users/me/devices").contentType(MediaType.APPLICATION_JSON)
                .content("{\"platform\":\"android\",\"pushToken\":\"" + token
                        + "\",\"deviceName\":\"Pixel 9\",\"appVersion\":\"1.0.0\"}"));
    }

    private UUID event(TestUser owner) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO event (id, owner_id, title, category_id, starts_at, ends_at, visibility, currency, status)
                VALUES (?, ?, 'Rooftop', (SELECT min(id) FROM category), now() + interval '1 day',
                        now() + interval '2 days', 'public', 'EUR', 'active')
                """, id, owner.id());
        jdbc.update(
                "INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, 'owner', 'accepted')",
                id, owner.id());
        return id;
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

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    private ResultActions call(TestUser as, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }
}
