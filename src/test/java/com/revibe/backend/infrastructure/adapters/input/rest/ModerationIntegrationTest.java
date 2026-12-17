package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revibe.backend.support.HttpIntegrationTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Lo que hacen los moderadores, por HTTP contra PostgreSQL real. */
class ModerationIntegrationTest extends HttpIntegrationTest {

    private static final String REPORTS = "/api/v1/moderation/reports";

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
