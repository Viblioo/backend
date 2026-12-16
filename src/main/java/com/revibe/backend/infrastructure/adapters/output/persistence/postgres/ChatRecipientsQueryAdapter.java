package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.notification.ChatRecipientsPort;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** SQL a mano, como EventParticipantQueryAdapter: cruza participantes, usuarios y bloqueos en una consulta. */
@Component
@RequiredArgsConstructor
public class ChatRecipientsQueryAdapter implements ChatRecipientsPort {

    private static final String FIND = """
            SELECT p.user_id
              FROM event_participant p
              JOIN users u ON u.id = p.user_id
             WHERE p.event_id = :eventId
               AND p.status = 'accepted'
               AND p.user_id <> :senderId
               AND u.status = 'active'
               AND (p.chat_muted_until IS NULL OR p.chat_muted_until <= :now)
               AND NOT EXISTS (SELECT 1 FROM user_block b
                                WHERE (b.blocker_id = p.user_id AND b.blocked_id = :senderId)
                                   OR (b.blocker_id = :senderId AND b.blocked_id = p.user_id))
            """;

    private final JdbcClient jdbc;

    @Override
    public List<UUID> findChatRecipients(UUID eventId, UUID senderId, Instant now) {
        return jdbc.sql(FIND)
                .param("eventId", eventId)
                .param("senderId", senderId)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query(UUID.class)
                .list();
    }
}
