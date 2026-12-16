package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.social.FollowCursor;
import com.revibe.backend.application.ports.output.social.FollowEntry;
import com.revibe.backend.application.ports.output.social.FollowQueryPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Listas de seguidores y seguidos con SQL a mano: paginación por (created_at, id), bloqueos y "¿le sigo yo?" en una
 * sola consulta. Usa los índices idx_follow_followed_created e idx_follow_follower_created (V15).
 */
@Component
@RequiredArgsConstructor
public class FollowQueryAdapter implements FollowQueryPort {

    // %1$s = columna de la otra persona, %2$s = columna del usuario cuya lista se pide
    private static final String TEMPLATE = """
            SELECT u.id, u.username, u.first_name, u.last_name, u.avatar_key, u.bio, u.is_private,
                   f.created_at AS since,
                   EXISTS (SELECT 1 FROM follow mine
                            WHERE mine.follower_id = :viewer AND mine.followed_id = u.id) AS followed_by_viewer
              FROM follow f
              JOIN users u ON u.id = f.%1$s
             WHERE f.%2$s = :userId
               AND u.status = 'active'
               AND NOT EXISTS (SELECT 1 FROM user_block b
                                WHERE (b.blocker_id = u.id AND b.blocked_id = :viewer)
                                   OR (b.blocker_id = :viewer AND b.blocked_id = u.id))
               AND (CAST(:afterAt AS timestamptz) IS NULL
                    OR (f.created_at, f.%1$s) < (CAST(:afterAt AS timestamptz), CAST(:afterId AS uuid)))
             ORDER BY f.created_at DESC, f.%1$s DESC
             LIMIT :limit
            """;

    private static final String FOLLOWERS = TEMPLATE.formatted("follower_id", "followed_id");
    private static final String FOLLOWING = TEMPLATE.formatted("followed_id", "follower_id");

    private final JdbcClient jdbc;

    @Override
    public List<FollowEntry> findFollowers(UUID userId, UUID viewerId, @Nullable
    FollowCursor after, int limit) {
        return run(FOLLOWERS, userId, viewerId, after, limit);
    }

    @Override
    public List<FollowEntry> findFollowing(UUID userId, UUID viewerId, @Nullable
    FollowCursor after, int limit) {
        return run(FOLLOWING, userId, viewerId, after, limit);
    }

    private List<FollowEntry> run(String sql, UUID userId, UUID viewerId, @Nullable
    FollowCursor after, int limit) {
        return jdbc.sql(sql)
                .param("userId", userId)
                .param("viewer", viewerId)
                .param("afterAt", after == null ? null : OffsetDateTime.ofInstant(after.createdAt(), ZoneOffset.UTC))
                .param("afterId", after == null ? null : after.userId())
                .param("limit", limit)
                .query(FollowQueryAdapter::map)
                .list();
    }

    private static FollowEntry map(ResultSet rs, int rowNum) throws SQLException {
        var user = new PublicUser(rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("first_name"),
                rs.getString("last_name"), rs.getString("avatar_key"), rs.getString("bio"),
                rs.getBoolean("is_private"));
        return new FollowEntry(user, rs.getTimestamp("since").toInstant(), rs.getBoolean("followed_by_viewer"));
    }
}
