package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.moderation.UserBanPort;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserBanAdapter implements UserBanPort {

    private final JdbcClient jdbc;

    @Override
    public boolean ban(UUID userId, UUID moderatorId, UUID reportId, Instant now) {
        boolean banned = jdbc.sql("""
                UPDATE users
                   SET status = 'suspended', banned_at = :now, banned_by = :moderatorId,
                       ban_reason = (SELECT reason FROM report WHERE id = :reportId)
                 WHERE id = :userId AND status = 'active' AND NOT is_moderator
                """)
                .param("now", timestamp(now))
                .param("moderatorId", moderatorId)
                .param("reportId", reportId)
                .param("userId", userId)
                .update() > 0;
        if (banned) {
            jdbc.sql("DELETE FROM user_devices WHERE user_id = :userId").param("userId", userId).update();
        }
        return banned;
    }

    @Override
    public boolean unban(UUID userId) {
        return jdbc.sql("""
                UPDATE users
                   SET status = 'active', banned_at = NULL, banned_by = NULL, ban_reason = NULL
                 WHERE id = :userId AND status = 'suspended'
                """)
                .param("userId", userId)
                .update() > 0;
    }
}
