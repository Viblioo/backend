package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.revibe.backend.application.ports.output.security.RateLimit;
import com.revibe.backend.application.ports.output.security.RateLimiterPort;
import com.revibe.backend.support.HttpIntegrationTest;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

/** Denuncias por HTTP contra PostgreSQL y Redis reales. */
class ReportIntegrationTest extends HttpIntegrationTest {

    @Autowired
    private RateLimiterPort limiter;

    @AfterEach
    void resetLimits() {
        createdUsers.forEach(id -> limiter.reset(RateLimit.REPORTS_PER_USER, id.toString()));
    }

    @Test
    void repeatingAnOpenReportReturnsTheSameOne() throws Exception {
        var ana = user("ana");
        var luis = user("luis");

        String id = read(report(ana, "user", luis.id()).andExpect(status().isCreated()), "$.id");
        report(ana, "user", luis.id()).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));

        // Cerrada la primera, se puede volver a denunciar
        jdbc.update("UPDATE report SET status = 'dismissed' WHERE id = ?::uuid", id);
        report(ana, "user", luis.id()).andExpect(status().isCreated());
        assertThat(count(ana)).isEqualTo(2);
    }

    @Test
    void simultaneousReportsLeaveOneRow() throws Exception {
        var ana = user("ana");
        var luis = user("luis");
        Callable<Integer> task = () -> report(ana, "user", luis.id()).andReturn().getResponse().getStatus();

        try (var pool = Executors.newFixedThreadPool(6)) {
            var statuses = pool.invokeAll(IntStream.range(0, 6).mapToObj(i -> task).toList());
            int created = 0;
            for (var status : statuses) {
                created += status.get() == 201 ? 1 : 0;
            }
            assertThat(created).isEqualTo(1);
        }
        assertThat(count(ana)).isEqualTo(1);
    }

    @Test
    void onlyWhatCanBeSeen() throws Exception {
        var ana = user("ana");
        var luis = user("luis");
        var eva = user("eva");
        UUID secret = event(luis, "private");
        UUID open = event(luis, "public");
        participant(secret, eva, "accepted");
        UUID photo = photo(secret, luis);
        UUID eventComment = comment(luis, open, null);
        UUID photoComment = comment(luis, null, photo);
        UUID post = postOf(luis, secret, photo);
        UUID postComment = postComment(eva, post);

        report(ana, "event", secret).andExpect(status().isNotFound());
        report(ana, "photo", photo).andExpect(status().isNotFound());
        report(ana, "comment", photoComment).andExpect(status().isNotFound());
        report(ana, "user", UUID.randomUUID()).andExpect(status().isNotFound());

        report(ana, "event", open).andExpect(status().isCreated());
        report(ana, "comment", eventComment).andExpect(status().isCreated());
        report(ana, "post", post).andExpect(status().isCreated()); // Luis tiene la cuenta pública
        report(ana, "post_comment", postComment).andExpect(status().isCreated());

        report(eva, "event", secret).andExpect(status().isCreated());
        report(eva, "photo", photo).andExpect(status().isCreated());
        report(eva, "comment", photoComment).andExpect(status().isCreated());

        block(luis, ana);
        report(ana, "user", luis.id()).andExpect(status().isNotFound());
        report(ana, "post", post).andExpect(status().isNotFound());
        report(ana, "post_comment", postComment).andExpect(status().isNotFound());
    }

    @Test
    void ownThingsAndBadDataAreRejected() throws Exception {
        var ana = user("ana");
        report(ana, "user", ana.id()).andExpect(status().isBadRequest());
        report(ana, "event", event(ana, "public")).andExpect(status().isBadRequest());
        report(ana, "message", UUID.randomUUID()).andExpect(status().isBadRequest()); // los chats son privados

        call(ana, post("/api/v1/reports"), "{\"targetType\":\"planet\",\"reason\":\"porque sí\",\"details\":\""
                + "x".repeat(1001) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.targetType").exists())
                .andExpect(jsonPath("$.errors.targetId").exists())
                .andExpect(jsonPath("$.errors.reason").exists())
                .andExpect(jsonPath("$.errors.details").exists());
        mvc.perform(post("/api/v1/reports")).andExpect(status().isUnauthorized());
    }

    @Test
    void theTwentyFirstInAnHourIsRejected() throws Exception {
        var ana = user("ana");
        var luis = user("luis");
        for (int i = 0; i < 20; i++) {
            report(ana, "user", luis.id()).andExpect(status().is2xxSuccessful());
        }
        report(ana, "user", luis.id()).andExpect(status().isTooManyRequests())
                .andExpect(result -> assertThat(result.getResponse().getHeader(HttpHeaders.RETRY_AFTER)).isNotNull());
    }

    private ResultActions report(TestUser as, String type, UUID target) throws Exception {
        return call(as, post("/api/v1/reports"), "{\"targetType\":\"" + type + "\",\"targetId\":\"" + target
                + "\",\"reason\":\"self_harm\",\"details\":\" algo \"}");
    }

    private int count(TestUser reporter) {
        return jdbc.queryForObject("SELECT count(*) FROM report WHERE reporter_id = ? AND details = 'algo'",
                Integer.class, reporter.id());
    }

    private UUID photo(UUID event, TestUser uploader) {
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

    private UUID comment(TestUser author, UUID event, UUID photo) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO comment (id, author_id, event_id, photo_id, body) VALUES (?, ?, ?, ?, 'hola')", id,
                author.id(), event, photo);
        return id;
    }

    private UUID postComment(TestUser author, UUID post) {
        return jdbc.queryForObject(
                "INSERT INTO post_comment (post_id, author_id, body) VALUES (?, ?, 'hola') RETURNING id", UUID.class,
                post, author.id());
    }

    /** En una sola sentencia: la clave de la portada es diferida y se comprueba al acabar la transacción. */
    private UUID postOf(TestUser author, UUID event, UUID photo) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                WITH p AS (
                  INSERT INTO post (id, author_id, event_id, title, place_name, lat, lon, cover_photo_id)
                  VALUES (?, ?, ?, 'Título', 'Sitio', 1, 1, ?) RETURNING id, cover_photo_id)
                INSERT INTO post_photo (post_id, photo_id, position) SELECT id, cover_photo_id, 0 FROM p
                """, id, author.id(), event, photo);
        return id;
    }
}
