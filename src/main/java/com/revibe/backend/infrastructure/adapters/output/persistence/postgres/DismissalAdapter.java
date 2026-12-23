package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.discovery.DismissalPort;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DismissalAdapter implements DismissalPort {

    private final JdbcClient jdbc;

    @Override
    public void add(UUID userId, Target target, UUID targetId) {
        run("""
                INSERT INTO discovery_dismissal (user_id, target_type, target_id) VALUES (:user, :type, :target)
                ON CONFLICT DO NOTHING
                """, userId, target, targetId);
    }

    @Override
    public void remove(UUID userId, Target target, UUID targetId) {
        run("""
                DELETE FROM discovery_dismissal
                 WHERE user_id = :user AND target_type = :type AND target_id = :target
                """, userId, target, targetId);
    }

    private void run(String sql, UUID userId, Target target, UUID targetId) {
        jdbc.sql(sql)
                .param("user", userId)
                .param("type", target.name().toLowerCase(Locale.ROOT))
                .param("target", targetId)
                .update();
    }
}
