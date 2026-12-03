package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.event.ParticipantQueryPort;
import com.revibe.backend.application.ports.output.event.ParticipantSummary;
import com.revibe.backend.domain.model.ParticipantRole;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * SQL a mano, como UserQueryAdapter: cruza event_participant con users y filtra bloqueos. Al no pasar por JPA, los
 * converters no intervienen: role y status se pasan de minúsculas a enum (y al revés) aquí.
 */
@Component
@RequiredArgsConstructor
public class EventParticipantQueryAdapter implements ParticipantQueryPort {

    private static final String FIND_BY_EVENT = """
            SELECT u.id, u.username, u.first_name, u.last_name, u.avatar_key,
                   p.role, p.status, p.invited_by, p.created_at, p.last_read_message_id
              FROM event_participant p
              JOIN users u ON u.id = p.user_id
             WHERE p.event_id = :eventId
               AND p.status = :status
               AND u.status = 'active'
               AND NOT EXISTS (SELECT 1 FROM user_block b
                                WHERE (b.blocker_id = u.id AND b.blocked_id = :viewer)
                                   OR (b.blocker_id = :viewer AND b.blocked_id = u.id))
             ORDER BY p.created_at, u.username
             LIMIT 500
            """;

    private final JdbcClient jdbc;

    @Override
    public List<ParticipantSummary> findByEvent(UUID eventId, ParticipantStatus status, UUID viewerId) {
        return jdbc.sql(FIND_BY_EVENT)
                .param("eventId", eventId)
                .param("status", status.name().toLowerCase(Locale.ROOT))
                .param("viewer", viewerId)
                .query(EventParticipantQueryAdapter::map)
                .list();
    }

    private static ParticipantSummary map(ResultSet rs, int rowNum) throws SQLException {
        return new ParticipantSummary(rs.getObject("id", UUID.class), rs.getString("username"),
                rs.getString("first_name"), rs.getString("last_name"), rs.getString("avatar_key"),
                ParticipantRole.valueOf(rs.getString("role").toUpperCase(Locale.ROOT)),
                ParticipantStatus.valueOf(rs.getString("status").toUpperCase(Locale.ROOT)),
                rs.getObject("invited_by", UUID.class),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("last_read_message_id", UUID.class));
    }
}
