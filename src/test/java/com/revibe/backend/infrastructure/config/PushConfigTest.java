package com.revibe.backend.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.infrastructure.adapters.output.push.LogPushSenderAdapter;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class PushConfigTest {

    private final PushConfig config = new PushConfig();

    @Test
    void withoutCredentialsItOnlyLogs() throws IOException {
        assertThat(config.pushSender("")).isInstanceOf(LogPushSenderAdapter.class);
        assertThat(config.pushSender(" ")).isInstanceOf(LogPushSenderAdapter.class);
    }

    @Test
    void aMissingFileStopsTheApp() {
        assertThatThrownBy(() -> config.pushSender("no-existe.json")).isInstanceOf(IOException.class);
    }
}
