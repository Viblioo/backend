package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revibe.backend.application.ports.output.security.PasswordHasherPort;
import com.revibe.backend.support.HttpIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Lo que hacen los moderadores, por HTTP contra PostgreSQL real. */
class ModerationIntegrationTest extends HttpIntegrationTest {

    private static final String REPORTS = "/api/v1/moderation/reports";
    private static final String UNBAN = "/api/v1/moderation/users/{id}/unban";

    @Autowired
    private PasswordHasherPort passwordHasher;

    private TestUser moderator;
    private TestUser ana;
    private TestUser luis;

    @BeforeEach
    void setUp() {
        moderator = user("mod");
        jdbc.update("UPDATE users SET is_moderator = true WHERE id = ?", moderator.id());
        ana = user("ana");
        luis = user("luis");
    }

    @Test
    void onlyForModerators() throws Exception {
        UUID report = report(ana, "user", luis.id());

        call(ana, get(REPORTS)).andExpect(status().isForbidden());
        resolve(ana, report, "dismiss").andExpect(status().isForbidden());
        mvc.perform(get(REPORTS)).andExpect(status().isUnauthorized());
    }

    @Test
    void meSaysWhoIsAModerator() throws Exception {
        call(moderator, get("/api/v1/users/me")).andExpect(status().isOk())
                .andExpect(jsonPath("$.isModerator").value(true));
        call(ana, get("/api/v1/users/me")).andExpect(status().isOk()).andExpect(jsonPath("$.isModerator").value(false));
    }

    @Test
    void deletesAReportedPostAndClosesAllItsReports() throws Exception {
        UUID event = endedEvent();
        UUID photo = photo(event, luis);
        UUID post = postOf(luis, event, photo);
        UUID first = report(ana, "post", post);
        UUID second = report(moderator, "post", post);

        JsonNode open = find(first, "open");
        assertThat(open.at("/targetType").asString()).isEqualTo("post");
        assertThat(open.at("/content/text").asString()).isEqualTo("Título");
        assertThat(open.at("/content/author/id").asString()).isEqualTo(luis.id().toString());
        assertThat(open.at("/content/photoUrls")).hasSize(1);
        assertThat(open.at("/content/photoUrls/0").asString()).contains(photo.toString());

        resolve(moderator, first, "delete_content").andExpect(status().isNoContent());

        assertThat(count("post", post)).isZero();
        assertThat(photoStatus(photo)).isEqualTo("ready"); // sigue en el álbum
        JsonNode closed = find(second, "actioned");
        assertThat(closed.hasNonNull("content")).isFalse();
        assertThat(closed.at("/reviewNote").asString()).isEqualTo("fuera");
        assertThat(jdbc.queryForObject("SELECT reviewed_by FROM report WHERE id = ?", UUID.class, second))
                .isEqualTo(moderator.id());
        resolve(moderator, second, "dismiss").andExpect(status().isConflict());
    }

    @Test
    void deletesAReportedComment() throws Exception {
        UUID event = endedEvent();
        UUID post = postOf(luis, event, photo(event, luis));
        UUID comment = postComment(ana, post);
        UUID report = report(luis, "post_comment", comment);

        assertThat(find(report, "open").at("/content/text").asString()).isEqualTo("hola");
        resolve(moderator, report, "delete_content").andExpect(status().isNoContent());

        assertThat(count("post_comment", comment)).isZero();
        assertThat(count("post", post)).isOne();
    }

    @Test
    void aPhotoStaysHiddenUntilTheAlbumIsRevealedButCanBeDeleted() throws Exception {
        UUID event = event(luis, "public"); // aún no ha acabado
        participant(event, ana, "accepted");
        UUID photo = photo(event, luis);
        UUID report = report(ana, "photo", photo);

        JsonNode content = find(report, "open").at("/content");
        assertThat(content.at("/photosHidden").asBoolean()).isTrue();
        assertThat(content.at("/photoUrls")).isEmpty();

        end(event);
        content = find(report, "open").at("/content");
        assertThat(content.at("/photosHidden").asBoolean()).isFalse();
        assertThat(content.at("/photoUrls")).hasSize(1);

        resolve(moderator, report, "delete_content").andExpect(status().isNoContent());
        assertThat(photoStatus(photo)).isEqualTo("deleted");
    }

    @Test
    void peopleAndEventsCanOnlyBeClosed() throws Exception {
        UUID event = event(luis, "public");
        UUID user = report(ana, "user", luis.id());
        UUID plan = report(ana, "event", event);

        assertThat(find(plan, "open").at("/content/text").asString()).isEqualTo("Rooftop");
        resolve(moderator, user, "delete_content").andExpect(status().isBadRequest());
        resolve(moderator, user, "mark_actioned").andExpect(status().isNoContent());
        resolve(moderator, plan, "dismiss").andExpect(status().isNoContent());

        assertThat(find(user, "actioned")).isNotNull();
        assertThat(find(plan, "dismissed")).isNotNull();
        assertThat(count("event", event)).isOne();
    }

    @Test
    void badRequests() throws Exception {
        resolve(moderator, UUID.randomUUID(), "dismiss").andExpect(status().isNotFound());
        resolve(moderator, UUID.randomUUID(), "ban").andExpect(status().isBadRequest());
        call(moderator, get(REPORTS).param("status", "x")).andExpect(status().isBadRequest());
        call(moderator, get(REPORTS).param("cursor", "x")).andExpect(status().isBadRequest());
    }

    @Test
    void bansTheAuthorFromTheReportAndCanUndoIt() throws Exception {
        jdbc.update("UPDATE users SET password_hash = ? WHERE id = ?", passwordHasher.hash("secreta123"), luis.id());
        jdbc.update("INSERT INTO user_devices (user_id, platform, push_token) VALUES (?, 'android', ?)", luis.id(),
                "tok-" + luis.id());
        UUID event = endedEvent();
        UUID post = postOf(luis, event, photo(event, luis));
        UUID comment = postComment(luis, post);
        UUID aboutComment = report(ana, "post_comment", comment);
        UUID aboutHim = report(ana, "user", luis.id());

        resolveAndBan(aboutComment, "delete_content").andExpect(status().isNoContent());

        assertThat(count("post_comment", comment)).isZero();
        assertThat(count("post", post)).isOne(); // lo demás no se borra
        JsonNode closed = find(aboutComment, "actioned");
        assertThat(closed.hasNonNull("content")).isFalse();
        assertThat(closed.at("/targetAuthor/id").asString()).isEqualTo(luis.id().toString());
        assertThat(closed.at("/authorBanned").asBoolean()).isTrue();
        assertThat(find(aboutHim, "actioned")).isNotNull();
        var row = jdbc.queryForMap("SELECT status, banned_by, ban_reason, banned_at FROM users WHERE id = ?",
                luis.id());
        assertThat(row).containsEntry("status", "suspended")
                .containsEntry("banned_by", moderator.id())
                .containsEntry("ban_reason", "spam");
        assertThat(row.get("banned_at")).isNotNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_devices WHERE user_id = ?", Integer.class,
                luis.id())).isZero();

        call(luis, get("/api/v1/events")).andExpect(status().isUnauthorized());
        login(luis).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value("suspended"));

        call(ana, post(UNBAN, luis.id())).andExpect(status().isForbidden());
        call(moderator, post(UNBAN, luis.id())).andExpect(status().isNoContent());
        call(moderator, post(UNBAN, luis.id())).andExpect(status().isNotFound());
        login(luis).andExpect(status().isOk());
        assertThat(find(aboutComment, "actioned").at("/authorBanned").asBoolean()).isFalse();
    }

    @Test
    void bansTheAuthorEvenIfTheyDeletedItFirst() throws Exception {
        UUID event = endedEvent();
        UUID comment = postComment(luis, postOf(luis, event, photo(event, luis)));
        UUID report = report(ana, "post_comment", comment);
        jdbc.update("DELETE FROM post_comment WHERE id = ?", comment);

        resolveAndBan(report, "mark_actioned").andExpect(status().isNoContent());

        assertThat(userStatus(luis)).isEqualTo("suspended");
    }

    @Test
    void banRulesOverHttp() throws Exception {
        UUID aboutModerator = report(ana, "user", moderator.id());
        resolveAndBan(aboutModerator, "mark_actioned").andExpect(status().isForbidden());
        assertThat(userStatus(moderator)).isEqualTo("active");

        UUID aboutLuis = report(ana, "user", luis.id());
        resolveAndBan(aboutLuis, "dismiss").andExpect(status().isBadRequest());
        resolveAndBan(aboutLuis, "delete_content").andExpect(status().isBadRequest());
        assertThat(userStatus(luis)).isEqualTo("active"); // se deshace todo
        assertThat(find(aboutLuis, "open")).isNotNull();
    }

    private ResultActions resolveAndBan(UUID report, String action) throws Exception {
        return call(moderator, post(REPORTS + "/{id}/resolve", report),
                "{\"action\":\"" + action + "\",\"banUser\":true}");
    }

    private ResultActions login(TestUser user) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user.username() + "\",\"password\":\"secreta123\"}"));
    }

    private String userStatus(TestUser user) {
        return jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, user.id());
    }

    /** Pasa las páginas de una en una, que de paso prueba el cursor: en la BD puede haber denuncias de otros. */
    private JsonNode find(UUID report, String status) throws Exception {
        String cursor = null;
        do {
            var request = get(REPORTS).param("status", status).param("limit", "1");
            var response = call(moderator, cursor == null ? request : request.param("cursor", cursor))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse();
            JsonNode page = new ObjectMapper().readTree(response.getContentAsString(StandardCharsets.UTF_8));
            for (JsonNode item : page.at("/items")) {
                if (report.toString().equals(item.at("/id").asString())) {
                    return item;
                }
            }
            cursor = page.hasNonNull("nextCursor") ? page.at("/nextCursor").asString() : null;
        } while (cursor != null);
        throw new AssertionError("No está la denuncia " + report);
    }

    private UUID endedEvent() {
        UUID event = event(luis, "public");
        end(event);
        return event;
    }

    private void end(UUID event) {
        jdbc.update("UPDATE event SET starts_at = now() - interval '2 days', ends_at = now() - interval '1 day' "
                + "WHERE id = ?", event);
    }

    private UUID report(TestUser as, String type, UUID target) throws Exception {
        String id = read(call(as, post("/api/v1/reports"), "{\"targetType\":\"" + type + "\",\"targetId\":\""
                + target + "\",\"reason\":\"spam\"}").andExpect(status().isCreated()), "$.id");
        return UUID.fromString(id);
    }

    private ResultActions resolve(TestUser as, UUID report, String action) throws Exception {
        return call(as, post(REPORTS + "/{id}/resolve", report),
                "{\"action\":\"" + action + "\",\"note\":\" fuera \"}");
    }

    private String photoStatus(UUID photo) {
        return jdbc.queryForObject("SELECT status FROM photo WHERE id = ?", String.class, photo);
    }

    private int count(String table, UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE id = ?", Integer.class, id);
    }
}
