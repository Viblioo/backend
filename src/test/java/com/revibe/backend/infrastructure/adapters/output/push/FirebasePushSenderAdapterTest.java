package com.revibe.backend.infrastructure.adapters.output.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.api.client.http.LowLevelHttpRequest;
import com.google.api.client.http.LowLevelHttpResponse;
import com.google.api.client.testing.http.MockHttpTransport;
import com.google.api.client.testing.http.MockLowLevelHttpRequest;
import com.google.api.client.testing.http.MockLowLevelHttpResponse;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.revibe.backend.application.ports.output.notification.PushMessage;
import com.revibe.backend.application.ports.output.notification.PushResult;
import com.revibe.backend.application.ports.output.notification.PushResult.Status;
import java.io.IOException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** El SDK de Firebase de verdad contra un servidor HTTP simulado: no sale nada a internet. */
class FirebasePushSenderAdapterTest {

    private static final PushMessage MESSAGE = new PushMessage("Título", "Cuerpo", Map.of("type", "follow"),
            "follow:1");

    private final Queue<String> sentBodies = new ConcurrentLinkedQueue<>();
    private FirebasePushSenderAdapter adapter;

    @BeforeEach
    void setUp() {
        var options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.create(
                        new AccessToken("test", Date.from(Instant.now().plusSeconds(3600)))))
                .setProjectId("revibe-test")
                .setHttpTransport(new FakeFcm())
                .build();
        adapter = new FirebasePushSenderAdapter(FirebaseApp.initializeApp(options, "test-" + UUID.randomUUID()));
    }

    @AfterEach
    void tearDown() {
        adapter.close();
    }

    @Test
    void mapsEachAnswerToItsToken() {
        assertThat(adapter.send(List.of("ok", "unregistered", "invalid", "other-project"), MESSAGE)).containsExactly(
                new PushResult("ok", Status.SENT),
                new PushResult("unregistered", Status.INVALID_TOKEN),
                new PushResult("invalid", Status.INVALID_TOKEN),
                new PushResult("other-project", Status.FAILED));
        assertThat(sentBodies).hasSize(4)
                .allSatisfy(body -> assertThat(body).contains("Título", "Cuerpo", "\"type\":\"follow\"",
                        "\"tag\":\"follow:1\"", "\"apns-collapse-id\":\"follow:1\""));
    }

    @Test
    void splitsMoreThanFiveHundredTokens() {
        List<String> tokens = java.util.stream.IntStream.range(0, 501).mapToObj(i -> "ok" + i).toList();

        assertThat(adapter.send(tokens, MESSAGE)).hasSize(501).allMatch(r -> r.status() == Status.SENT);
    }

    @Test
    void closingDeletesTheFirebaseApp() {
        adapter.close();

        assertThatThrownBy(() -> adapter.send(List.of("ok"), MESSAGE)).isInstanceOf(IllegalStateException.class);
    }

    private class FakeFcm extends MockHttpTransport {

        @Override
        public LowLevelHttpRequest buildRequest(String method, String url) {
            return new MockLowLevelHttpRequest(url) {
                @Override
                public LowLevelHttpResponse execute() throws IOException {
                    String body = getContentAsString();
                    sentBodies.add(body);
                    if (body.contains("\"token\":\"unregistered\"")) {
                        return error(404, "NOT_FOUND", "UNREGISTERED");
                    }
                    if (body.contains("\"token\":\"invalid\"")) {
                        return error(400, "INVALID_ARGUMENT", "INVALID_ARGUMENT");
                    }
                    if (body.contains("\"token\":\"other-project\"")) {
                        return error(403, "PERMISSION_DENIED", "SENDER_ID_MISMATCH");
                    }
                    return json(200, "{\"name\":\"projects/revibe-test/messages/1\"}");
                }
            };
        }

        private LowLevelHttpResponse error(int status, String code, String fcmCode) {
            return json(status, """
                    {"error": {"status": "%s", "message": "x", "details": [
                      {"@type": "type.googleapis.com/google.firebase.fcm.v1.FcmError", "errorCode": "%s"}]}}
                    """.formatted(code, fcmCode));
        }

        private LowLevelHttpResponse json(int status, String content) {
            return new MockLowLevelHttpResponse().setStatusCode(status)
                    .setContentType("application/json")
                    .setContent(content);
        }
    }
}
