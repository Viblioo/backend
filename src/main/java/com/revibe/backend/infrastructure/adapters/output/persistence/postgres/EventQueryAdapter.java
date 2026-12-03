package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.event.EventListItem;
import com.revibe.backend.application.ports.output.event.EventQueryPort;
import com.revibe.backend.domain.model.Event;
import com.revibe.backend.domain.model.EventStatus;
import com.revibe.backend.domain.model.EventVisibility;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * SQL a mano: la visibilidad del mapa cruza event, event_participant, follow, friendship y user_block en una consulta.
 * friendship guarda cada pareja una vez con user_a < user_b, por eso se usan LEAST/GREATEST.
 */
@Component
@RequiredArgsConstructor
public class EventQueryAdapter implements EventQueryPort {

    private static final String FIND_VISIBLE_FOR_MAP = """
            SELECT e.id, e.owner_id, e.title, e.description, e.category_id, e.place_name, e.lat, e.lon,
                   e.starts_at, e.ends_at, e.visibility, e.max_participants, e.cover_key, e.currency, e.status,
                   e.created_at, e.updated_at,
                   (SELECT count(*) FROM event_participant c
                     WHERE c.event_id = e.id AND c.status = 'accepted') AS participant_count,
                   me.status AS my_status
              FROM event e
              LEFT JOIN event_participant me ON me.event_id = e.id AND me.user_id = :viewer
             WHERE e.status = 'active'
               AND COALESCE(e.ends_at, e.starts_at + INTERVAL '12 hours') > :now
               AND NOT EXISTS (SELECT 1 FROM user_block b
                                WHERE (b.blocker_id = e.owner_id AND b.blocked_id = :viewer)
                                   OR (b.blocker_id = :viewer AND b.blocked_id = e.owner_id))
               AND (e.owner_id = :viewer
                    OR me.status IN ('accepted', 'requested', 'invited')
                    OR (e.visibility = 'public'
                        AND (EXISTS (SELECT 1 FROM follow f
                                      WHERE (f.follower_id = :viewer AND f.followed_id = e.owner_id)
                                         OR (f.follower_id = e.owner_id AND f.followed_id = :viewer))
                             OR EXISTS (SELECT 1 FROM friendship fr
                                         WHERE fr.user_a = LEAST(e.owner_id, :viewer)
                                           AND fr.user_b = GREATEST(e.owner_id, :viewer))))
                    OR (e.visibility = 'friends'
                        AND EXISTS (SELECT 1 FROM friendship fr
                                     WHERE fr.user_a = LEAST(e.owner_id, :viewer)
                                       AND fr.user_b = GREATEST(e.owner_id, :viewer))))
             ORDER BY e.starts_at, e.id
             LIMIT :limit
            """;

    private final JdbcClient jdbc;

    @Override
    public List<EventListItem> findVisibleForMap(UUID viewerId, Instant now, int limit) {
        return jdbc.sql(FIND_VISIBLE_FOR_MAP)
                .param("viewer", viewerId)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .param("limit", limit)
                .query(EventQueryAdapter::map)
                .list();
    }

    private static EventListItem map(ResultSet rs, int rowNum) throws SQLException {
        Event event = new Event(
                rs.getObject("id", UUID.class),
                rs.getObject("owner_id", UUID.class),
                rs.getString("title"),
                rs.getString("description"),
                rs.getShort("category_id"), // 0 si es null, como en EventEntity
                rs.getString("place_name"),
                rs.getBigDecimal("lat"),
                rs.getBigDecimal("lon"),
                instant(rs, "starts_at"),
                instant(rs, "ends_at"),
                EventVisibility.valueOf(rs.getString("visibility").toUpperCase(Locale.ROOT)),
                rs.getObject("max_participants", Integer.class),
                rs.getString("cover_key"),
                rs.getString("currency"),
                EventStatus.valueOf(rs.getString("status").toUpperCase(Locale.ROOT)),
                instant(rs, "created_at"),
                instant(rs, "updated_at"));
        String myStatus = rs.getString("my_status");
        return new EventListItem(event, rs.getLong("participant_count"),
                myStatus != null ? ParticipantStatus.valueOf(myStatus.toUpperCase(Locale.ROOT)) : null);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts != null ? ts.toInstant() : null;
    }
}
