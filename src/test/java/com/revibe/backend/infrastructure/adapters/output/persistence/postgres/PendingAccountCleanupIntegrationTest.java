package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static org.assertj.core.api.Assertions.assertThat;

import com.revibe.backend.application.ports.output.user.UserRepositoryPort;
import com.revibe.backend.support.IntegrationTest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * La consulta de borrado contra PostgreSQL. Usa fechas del año 2000 y un corte justo después, para no tocar las cuentas
 * PENDING reales de la BD de desarrollo.
 */
class PendingAccountCleanupIntegrationTest extends IntegrationTest {

    private static final Instant OLD = Instant.parse("2000-01-01T00:00:00Z");
    private static final Instant CUTOFF = Instant.parse("2000-01-08T00:00:00Z");
    private static final Instant RECENT = Instant.parse("2000-01-10T00:00:00Z");

    @Autowired
    private UserRepositoryPort users;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TransactionTemplate tx;

    private final List<UUID> created = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        created.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
    }

    @Test
    void deletesOnlyPendingAccountsCreatedBeforeTheCutoff() {
        UUID oldPending = insertUser("pending", OLD);
        UUID recentPending = insertUser("pending", RECENT);
        UUID oldActive = insertUser("active", OLD);

        Integer deleted = tx.execute(status -> users.deletePendingCreatedBefore(CUTOFF));

        assertThat(deleted).isEqualTo(1);
        assertThat(users.findById(oldPending)).isEmpty();
        assertThat(users.findById(recentPending)).isPresent();
        assertThat(users.findById(oldActive)).isPresent();
    }

    private UUID insertUser(String status, Instant createdAt) {
        String suffix = HexFormat.of().formatHex(UUID.randomUUID().toString().getBytes()).substring(0, 10);
        UUID id = jdbc.queryForObject("""
                INSERT INTO users (username, email, password_hash, first_name, birth_date, status, created_at)
                VALUES (?, ?, 'x', 'Test', DATE '2000-05-14', ?, ?)
                RETURNING id
                """, UUID.class, "t_" + suffix, suffix + "@example.com", status, Timestamp.from(createdAt));
        created.add(id);
        return id;
    }
}
