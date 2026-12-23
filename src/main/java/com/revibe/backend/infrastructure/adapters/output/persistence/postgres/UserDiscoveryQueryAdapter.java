package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.discovery.PastPlan;
import com.revibe.backend.application.ports.output.discovery.UserDiscoveryQueryPort;
import com.revibe.backend.application.ports.output.user.PublicUser;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** SQL a mano: cruza cuenta, edad, follow, solicitudes y bloqueos en una consulta. */
@Component
@RequiredArgsConstructor
public class UserDiscoveryQueryAdapter implements UserDiscoveryQueryPort {

    private static final String SELECT = "SELECT u.id, u.username, u.first_name, u.last_name, u.avatar_key, u.bio, "
            + "u.is_private FROM users u ";

    private static final String SUGGESTABLE = """
            WHERE u.status = 'active'
              AND u.id <> :viewer
              AND NOT EXISTS (SELECT 1 FROM discovery_dismissal d
                               WHERE d.user_id = :viewer AND d.target_type = 'user' AND d.target_id = u.id)
              AND (u.birth_date <= :adultsBornUntil)
                  = (SELECT v.birth_date <= :adultsBornUntil FROM users v WHERE v.id = :viewer)
              AND NOT EXISTS (SELECT 1 FROM follow f
                               WHERE f.follower_id = :viewer AND f.followed_id = u.id)
              AND NOT EXISTS (SELECT 1 FROM follow_request r
                               WHERE r.sender_id = :viewer AND r.receiver_id = u.id AND r.status = 'pending')
              AND NOT EXISTS (SELECT 1 FROM user_block b
                               WHERE (b.blocker_id = u.id AND b.blocked_id = :viewer)
                                  OR (b.blocker_id = :viewer AND b.blocked_id = u.id))
            """;

    private static final String FIND_SUGGESTABLE = SELECT + SUGGESTABLE + " AND u.id = ANY(CAST(:ids AS uuid[]))";

    private static final String FIND_POPULAR = SELECT + """
            JOIN (SELECT followed_id, count(*) AS total FROM follow GROUP BY followed_id) followers
              ON followers.followed_id = u.id
            """ + SUGGESTABLE + """
              AND NOT u.is_private
              AND u.id <> ALL(CAST(:excluded AS uuid[]))
            ORDER BY followers.total DESC, u.id
            LIMIT :limit
            """;

    private static final String FIND_PAST_PLANS = """
            SELECT e.id, e.title, e.starts_at
              FROM event e
              JOIN event_participant me ON me.event_id = e.id AND me.user_id = :viewer AND me.status = 'accepted'
             WHERE e.id = ANY(CAST(:ids AS uuid[]))
               AND e.status = 'active'
               AND e.starts_at <= :now
            """;

    private final JdbcClient jdbc;

    @Override
    public List<PublicUser> findSuggestable(UUID viewerId, Collection<UUID> userIds, LocalDate adultsBornUntil) {
        return jdbc.sql(FIND_SUGGESTABLE)
                .param("viewer", viewerId)
                .param("ids", array(userIds))
                .param("adultsBornUntil", adultsBornUntil)
                .query(UserDiscoveryQueryAdapter::map)
                .list();
    }

    @Override
    public List<PublicUser> findPopular(UUID viewerId, Collection<UUID> excluded, LocalDate adultsBornUntil,
            int limit) {
        return jdbc.sql(FIND_POPULAR)
                .param("viewer", viewerId)
                .param("excluded", array(excluded))
                .param("adultsBornUntil", adultsBornUntil)
                .param("limit", limit)
                .query(UserDiscoveryQueryAdapter::map)
                .list();
    }

    @Override
    public List<PastPlan> findPastPlans(UUID viewerId, Collection<UUID> eventIds, Instant now) {
        return jdbc.sql(FIND_PAST_PLANS)
                .param("viewer", viewerId)
                .param("ids", array(eventIds))
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query((rs, row) -> new PastPlan(rs.getObject("id", UUID.class), rs.getString("title"),
                        rs.getTimestamp("starts_at").toInstant()))
                .list();
    }

    /** Como array y no como IN (...): con la lista vacía sigue siendo SQL válido. */
    private static String[] array(Collection<UUID> ids) {
        return ids.stream().map(UUID::toString).toArray(String[]::new);
    }

    private static PublicUser map(ResultSet rs, int rowNum) throws SQLException {
        return new PublicUser(rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("first_name"),
                rs.getString("last_name"), rs.getString("avatar_key"), rs.getString("bio"),
                rs.getBoolean("is_private"));
    }
}
