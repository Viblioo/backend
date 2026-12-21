package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static org.assertj.core.api.Assertions.assertThat;

import com.revibe.backend.application.ports.output.social.SocialLockPort;
import com.revibe.backend.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** El candado por pareja contra el PostgreSQL real: dura hasta el commit y no depende del orden de los ids. */
class SocialLockAdapterIntegrationTest extends IntegrationTest {

    @Autowired
    private SocialLockPort lock;
    @Autowired
    private PlatformTransactionManager txManager;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> createdUsers = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
    }

    @Test
    void secondTransactionWaitsUntilTheFirstCommits() throws Exception {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        assertSerialized(l -> l.lockPair(a, b), l -> l.lockPair(b, a));
    }

    @Test
    void requestLockIsTheSameAsThePairLock() throws Exception {
        UUID sender = user();
        UUID receiver = user();
        UUID requestId = UUID.randomUUID();
        jdbc.update("INSERT INTO follow_request (id, sender_id, receiver_id, status) VALUES (?, ?, ?, 'pending')",
                requestId, sender, receiver);

        assertSerialized(l -> l.lockPairOfRequest(requestId), l -> l.lockPair(receiver, sender));
    }

    @Test
    void differentPairsDoNotWait() throws Exception {
        UUID a = UUID.randomUUID();
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var holder = CompletableFuture.runAsync(() -> inTx(l -> {
            l.lockPair(a, UUID.randomUUID());
            held.countDown();
            await(release);
        }));
        held.await(5, TimeUnit.SECONDS);

        var other = CompletableFuture.runAsync(() -> inTx(l -> l.lockPair(a, UUID.randomUUID())));

        other.get(5, TimeUnit.SECONDS);
        release.countDown();
        holder.get(5, TimeUnit.SECONDS);
    }

    private void assertSerialized(Consumer<SocialLockPort> first, Consumer<SocialLockPort> second) throws Exception {
        var held = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var holder = CompletableFuture.runAsync(() -> inTx(l -> {
            first.accept(l);
            held.countDown();
            await(release);
        }));
        assertThat(held.await(5, TimeUnit.SECONDS)).isTrue();

        var waiter = CompletableFuture.runAsync(() -> inTx(second));
        Thread.sleep(300);
        assertThat(waiter).isNotDone();

        release.countDown();
        holder.get(5, TimeUnit.SECONDS);
        waiter.get(5, TimeUnit.SECONDS);
    }

    private void inTx(Consumer<SocialLockPort> work) {
        new TransactionTemplate(txManager).executeWithoutResult(status -> work.accept(lock));
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String name = "l_" + id.toString().replace("-", "").substring(20);
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, ?, 'x', 'Test', DATE '2000-01-01', 'active')
                """, id, name, name + "@example.com");
        createdUsers.add(id);
        return id;
    }
}
