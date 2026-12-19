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
        UUID post = postOf(luis, secret, photo);
        UUID postComment = postComment(eva, post);

        report(ana, "event", secret).andExpect(status().isNotFound());
        report(ana, "photo", photo).andExpect(status().isNotFound());
        report(ana, "user", UUID.randomUUID()).andExpect(status().isNotFound());

        report(ana, "event", open).andExpect(status().isCreated());
        report(ana, "post", post).andExpect(status().isCreated()); // Luis tiene la cuenta pública
        report(ana, "post_comment", postComment).andExpect(status().isCreated());

        report(eva, "event", secret).andExpect(status().isCreated());
        report(eva, "photo", photo).andExpect(status().isCreated());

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
        report(ana, "comment", UUID.randomUUID()).andExpect(status().isBadRequest()); // en el álbum no se comenta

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
}
