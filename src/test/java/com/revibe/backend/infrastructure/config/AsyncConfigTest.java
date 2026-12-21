package com.revibe.backend.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class AsyncConfigTest {

    @AfterEach
    void clear() {
        MDC.clear();
    }

    @Test
    void theTaskRunsWithTheContextOfWhoSubmittedIt() throws Exception {
        MDC.put("requestId", "abc123");
        var seen = new AtomicReference<String>();
        Runnable probe = AsyncConfig.mdcPropagation().decorate(() -> seen.set(MDC.get("requestId")));
        MDC.clear();

        Thread worker = new Thread(probe);
        worker.start();
        worker.join();

        assertThat(seen.get()).isEqualTo("abc123");
    }

    @Test
    void theWorkerThreadGetsItsOwnContextBackAfterTheTask() {
        MDC.put("requestId", "submitter");
        Runnable task = AsyncConfig.mdcPropagation().decorate(() -> MDC.put("extra", "x"));

        // Mismo hilo, otro contexto: así se comporta un hilo del pool que ya tenía el suyo
        MDC.clear();
        MDC.put("requestId", "worker");
        task.run();

        assertThat(MDC.get("requestId")).isEqualTo("worker");
        assertThat(MDC.get("extra")).isNull();
    }
}
