package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.discovery.EventDiscoveryQueryPort;
import com.revibe.backend.application.ports.output.discovery.GeoArea;
import com.revibe.backend.application.ports.output.discovery.SuggestedEvent;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * En PostgreSQL y no en Neo4j: el aforo, las invitaciones y los planes cancelados solo están aquí. Las reglas de a qué
 * planes se puede entrar son las de JoinEventService.
 */
@Component
@RequiredArgsConstructor
public class EventDiscoveryQueryAdapter implements EventDiscoveryQueryPort {

    // El \\: evita que Spring tome el corte del array por un parámetro
    // La distancia es la fórmula del haversine; sin punto de partida o sin coordenadas sale null
    private static final String JOINABLE = """
            WITH friend AS (
                SELECT u.id, u.username
                  FROM friendship f
                  JOIN users u ON u.id = CASE WHEN f.user_a = :viewer THEN f.user_b ELSE f.user_a END
                 WHERE (f.user_a = :viewer OR f.user_b = :viewer) AND u.status = 'active'),
            favorite AS (
                SELECT past.category_id
                  FROM event_participant p
                  JOIN event past ON past.id = p.event_id
                 WHERE p.user_id = :viewer AND p.status = 'accepted' AND past.category_id IS NOT NULL
                 GROUP BY past.category_id
                 ORDER BY count(*) DESC, past.category_id
                 LIMIT 3),
            here AS (
                SELECT CAST(:lat AS float8) AS lat, CAST(:lon AS float8) AS lon),
            joinable AS (
                SELECT e.*, NULL::text AS my_status,
                       (SELECT count(*) FROM event_participant c
                         WHERE c.event_id = e.id AND c.status = 'accepted') AS participant_count,
                       going.total AS friends_going, going.ids AS friend_ids,
                       e.category_id IN (SELECT category_id FROM favorite) AS is_favorite,
                       2 * 6371 * asin(sqrt(least(1,
                           power(sin(radians(e.lat::float8 - here.lat) / 2), 2)
                           + cos(radians(here.lat)) * cos(radians(e.lat::float8))
                             * power(sin(radians(e.lon::float8 - here.lon) / 2), 2)))) AS distance_km
                  FROM event e
                  JOIN users o ON o.id = e.owner_id AND o.status = 'active'
                 CROSS JOIN here
                 CROSS JOIN LATERAL (
                       SELECT count(*) AS total, (array_agg(friend.id ORDER BY friend.username))[1\\:3] AS ids
                         FROM event_participant p
                         JOIN friend ON friend.id = p.user_id
                        WHERE p.event_id = e.id AND p.status = 'accepted') going
                 WHERE e.status = 'active'
                   AND e.starts_at > :now
                   AND e.owner_id <> :viewer
                   AND NOT EXISTS (SELECT 1 FROM discovery_dismissal d
                                    WHERE d.user_id = :viewer AND d.target_type = 'event' AND d.target_id = e.id)
                   AND (e.visibility = 'public'
                        OR (e.visibility = 'friends' AND e.owner_id IN (SELECT id FROM friend)))
                   AND NOT EXISTS (SELECT 1 FROM event_participant me
                                    WHERE me.event_id = e.id AND me.user_id = :viewer)
                   AND NOT EXISTS (SELECT 1 FROM user_block b
                                    WHERE (b.blocker_id = e.owner_id AND b.blocked_id = :viewer)
                                       OR (b.blocker_id = :viewer AND b.blocked_id = e.owner_id)))
            SELECT * FROM joinable
             WHERE (max_participants IS NULL OR participant_count < max_participants)
            """;

    // Un amigo que va (10) pesa más que todo lo demás junto: estar al lado, 3; ser de lo que suele hacer, 3; empezar esta
    // semana, 2; y la gente que va, hasta 1. Más de 5 amigos cuentan como 5
    private static final String RECOMMENDED = JOINABLE + """
               AND (CAST(:radius AS float8) IS NULL OR distance_km <= CAST(:radius AS float8))
             ORDER BY 10 * least(friends_going, 5)
                      + coalesce(3 * (1 - distance_km / CAST(:radius AS float8)), 0)
                      + CASE WHEN is_favorite THEN 3 ELSE 0 END
                      + CASE WHEN starts_at < CAST(:now AS timestamptz) + interval '7 days' THEN 2 ELSE 0 END
                      + least(participant_count, 10) / 10.0 DESC,
                      starts_at, id
             LIMIT :limit
            """;

    private static final String WITH_FRIENDS = JOINABLE + """
               AND friends_going > 0
               AND starts_at < :until
             ORDER BY starts_at, id
             LIMIT :limit
            """;

    private final JdbcClient jdbc;

    @Override
    public List<SuggestedEvent> findRecommended(UUID viewerId, Instant now, @Nullable
    GeoArea area, int limit) {
        return joinable(RECOMMENDED, viewerId, now, area)
                .param("radius", area == null ? null : area.radiusKm())
                .param("limit", limit)
                .query(EventDiscoveryQueryAdapter::map)
                .list();
    }

    @Override
    public List<SuggestedEvent> findWithFriends(UUID viewerId, Instant now, Instant until, int limit) {
        return joinable(WITH_FRIENDS, viewerId, now, null)
                .param("until", OffsetDateTime.ofInstant(until, ZoneOffset.UTC))
                .param("limit", limit)
                .query(EventDiscoveryQueryAdapter::map)
                .list();
    }

    private JdbcClient.StatementSpec joinable(String sql, UUID viewerId, Instant now, @Nullable
    GeoArea area) {
        return jdbc.sql(sql)
                .param("viewer", viewerId)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .param("lat", area == null ? null : area.lat())
                .param("lon", area == null ? null : area.lon());
    }

    private static SuggestedEvent map(ResultSet rs, int rowNum) throws SQLException {
        Array friends = rs.getArray("friend_ids");
        return new SuggestedEvent(EventQueryAdapter.map(rs, rowNum), rs.getLong("friends_going"),
                friends == null ? List.of() : List.of((UUID[]) friends.getArray()),
                rs.getObject("distance_km", Double.class));
    }
}
