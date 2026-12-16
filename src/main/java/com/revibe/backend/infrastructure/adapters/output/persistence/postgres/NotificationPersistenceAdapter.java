package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.event.NotificationRequest;
import com.revibe.backend.application.ports.output.notification.NotificationCursor;
import com.revibe.backend.application.ports.output.notification.NotificationEntry;
import com.revibe.backend.application.ports.output.notification.NotificationRepositoryPort;
import com.revibe.backend.application.ports.output.notification.StoredNotification;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.domain.model.NotificationEntityType;
import com.revibe.backend.domain.model.NotificationType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Tabla notification con SQL a mano: agrupa con ON CONFLICT y pagina por (created_at, id), como FollowQueryAdapter. */
@Component
@RequiredArgsConstructor
public class NotificationPersistenceAdapter implements NotificationRepositoryPort {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, String>> DATA_TYPE = new TypeReference<>() {
    };

    /** El ON CONFLICT usa el índice único parcial uq_notification_unread_group (V17). */
    private static final String SAVE_OR_GROUP = """
            WITH actor AS (
              SELECT array_remove(ARRAY[CAST(:fromUserId AS uuid)], NULL) AS ids
            ), previous AS (
              SELECT actor_ids FROM notification
               WHERE to_user_id = :toUserId AND type = :type AND entity_id = :entityId AND read_at IS NULL
            )
            INSERT INTO notification AS n
                   (to_user_id, from_user_id, type, entity_type, entity_id, data, created_at, actor_ids)
            SELECT :toUserId, CAST(:fromUserId AS uuid), :type, :entityType, :entityId, CAST(:data AS jsonb),
                   CAST(:now AS timestamptz), ids
              FROM actor
            ON CONFLICT (to_user_id, type, entity_id) WHERE read_at IS NULL AND entity_id IS NOT NULL
            DO UPDATE SET from_user_id = EXCLUDED.from_user_id,
                          data = EXCLUDED.data,
                          created_at = EXCLUDED.created_at,
                          actor_ids = CASE WHEN n.actor_ids @> EXCLUDED.actor_ids THEN n.actor_ids
                                           ELSE n.actor_ids || EXCLUDED.actor_ids END
            RETURNING n.id, cardinality(n.actor_ids) AS actor_count,
                      COALESCE((SELECT p.actor_ids @> a.ids FROM previous p, actor a), false) AS repeated
            """;

    /**
     * Una notificación con actor solo se ve si sigue activo y no hay bloqueo. from_user_id pasa a NULL si se borra la
     * fila del usuario: se distingue de las que nunca tuvieron actor porque actor_ids no está vacío.
     */
    private static final String VISIBLE = """
              FROM notification n
              LEFT JOIN users u ON u.id = n.from_user_id
             WHERE n.to_user_id = :userId
               AND (cardinality(n.actor_ids) = 0
                    OR (u.status = 'active'
                        AND NOT EXISTS (SELECT 1 FROM user_block b
                                         WHERE (b.blocker_id = u.id AND b.blocked_id = :userId)
                                            OR (b.blocker_id = :userId AND b.blocked_id = u.id))))
            """;

    private static final String FIND = """
            SELECT n.id, n.type, n.entity_type, n.entity_id, n.data, n.read_at, n.created_at,
                   cardinality(n.actor_ids) AS actor_count,
                   u.id AS actor_id, u.username, u.first_name, u.last_name, u.avatar_key, u.bio, u.is_private
            """ + VISIBLE + """
               AND (CAST(:afterAt AS timestamptz) IS NULL
                    OR (n.created_at, n.id) < (CAST(:afterAt AS timestamptz), CAST(:afterId AS uuid)))
             ORDER BY n.created_at DESC, n.id DESC
             LIMIT :limit
            """;

    private static final String COUNT_UNREAD = "SELECT count(*) " + VISIBLE + " AND n.read_at IS NULL";

    private final JdbcClient jdbc;

    @Override
    public StoredNotification saveOrGroup(NotificationRequest request, Instant now) {
        return jdbc.sql(SAVE_OR_GROUP)
                .param("toUserId", request.toUserId())
                .param("fromUserId", request.fromUserId())
                .param("type", request.type().key())
                .param("entityType", request.entityType().key())
                .param("entityId", request.entityId())
                .param("data", JSON.writeValueAsString(request.data()))
                .param("now", utc(now))
                .query((rs, i) -> new StoredNotification(rs.getObject("id", UUID.class), rs.getInt("actor_count"),
                        rs.getBoolean("repeated")))
                .single();
    }

    @Override
    public List<NotificationEntry> findByUser(UUID userId, @Nullable
    NotificationCursor after, int limit) {
        return jdbc.sql(FIND)
                .param("userId", userId)
                .param("afterAt", after == null ? null : utc(after.createdAt()))
                .param("afterId", after == null ? null : after.id())
                .param("limit", limit)
                .query(NotificationPersistenceAdapter::map)
                .list();
    }

    @Override
    public long countUnread(UUID userId) {
        return jdbc.sql(COUNT_UNREAD).param("userId", userId).query(Long.class).single();
    }

    @Override
    public boolean markRead(UUID userId, UUID notificationId, Instant now) {
        return jdbc.sql("""
                UPDATE notification SET read_at = COALESCE(read_at, :now)
                 WHERE id = :id AND to_user_id = :userId
                """)
                .param("now", utc(now))
                .param("id", notificationId)
                .param("userId", userId)
                .update() > 0;
    }

    @Override
    public void markAllRead(UUID userId, Instant now) {
        jdbc.sql("UPDATE notification SET read_at = :now WHERE to_user_id = :userId AND read_at IS NULL")
                .param("now", utc(now))
                .param("userId", userId)
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static NotificationEntry map(ResultSet rs, int rowNum) throws SQLException {
        UUID actorId = rs.getObject("actor_id", UUID.class);
        PublicUser actor = actorId == null
                ? null
                : new PublicUser(actorId, rs.getString("username"), rs.getString("first_name"),
                        rs.getString("last_name"), rs.getString("avatar_key"), rs.getString("bio"),
                        rs.getBoolean("is_private"));
        return new NotificationEntry(rs.getObject("id", UUID.class), NotificationType.fromKey(rs.getString("type")),
                actor, rs.getInt("actor_count"), NotificationEntityType.fromKey(rs.getString("entity_type")),
                rs.getObject("entity_id", UUID.class), JSON.readValue(rs.getString("data"), DATA_TYPE),
                rs.getObject("read_at") != null, rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
