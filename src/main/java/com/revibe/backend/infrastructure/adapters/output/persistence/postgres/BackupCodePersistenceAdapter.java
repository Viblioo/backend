package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.security.BackupCodeRepositoryPort;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tabla user_2fa_backup_code (V16) con SQL a mano. */
@Component
@RequiredArgsConstructor
public class BackupCodePersistenceAdapter implements BackupCodeRepositoryPort {

    private final JdbcClient jdbc;

    @Override
    public void replace(UUID userId, List<String> codeHashes, Instant createdAt) {
        deleteAll(userId);
        for (String hash : codeHashes) {
            jdbc.sql("INSERT INTO user_2fa_backup_code (user_id, code_hash, created_at) VALUES (:u, :h, :at)")
                    .param("u", userId)
                    .param("h", hash)
                    .param("at", utc(createdAt))
                    .update();
        }
    }

    @Override
    public boolean consume(UUID userId, String codeHash, Instant usedAt) {
        // El WHERE used_at IS NULL hace que, con dos peticiones a la vez, solo una cambie la fila
        return jdbc.sql("""
                UPDATE user_2fa_backup_code SET used_at = :at
                 WHERE user_id = :u AND code_hash = :h AND used_at IS NULL
                """).param("u", userId).param("h", codeHash).param("at", utc(usedAt)).update() == 1;
    }

    @Override
    public int countUnused(UUID userId) {
        return jdbc.sql("SELECT count(*) FROM user_2fa_backup_code WHERE user_id = :u AND used_at IS NULL")
                .param("u", userId)
                .query(Integer.class)
                .single();
    }

    @Override
    public void deleteAll(UUID userId) {
        jdbc.sql("DELETE FROM user_2fa_backup_code WHERE user_id = :u").param("u", userId).update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
