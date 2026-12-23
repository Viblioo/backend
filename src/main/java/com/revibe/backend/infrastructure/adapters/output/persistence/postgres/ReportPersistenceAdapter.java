package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.input.moderation.ReportCommand;
import com.revibe.backend.application.ports.input.moderation.ReportResult;
import com.revibe.backend.application.ports.output.moderation.ReportCursor;
import com.revibe.backend.application.ports.output.moderation.ReportEntry;
import com.revibe.backend.application.ports.output.moderation.ReportRepositoryPort;
import com.revibe.backend.application.ports.output.moderation.ReportedTarget;
import com.revibe.backend.domain.model.ReportReason;
import com.revibe.backend.domain.model.ReportStatus;
import com.revibe.backend.domain.model.ReportTargetType;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReportPersistenceAdapter implements ReportRepositoryPort {

    /**
     * El DO UPDATE no cambia nada: está para que RETURNING devuelva también la fila que ya existía, en una sola
     * sentencia. xmax = 0 solo en las filas recién insertadas.
     */
    private static final String SAVE_OR_GET_OPEN = """
            INSERT INTO report (reporter_id, target_type, target_id, target_author_id, reason, details, created_at)
            VALUES (:reporterId, :targetType, :targetId, :targetAuthorId, :reason, :details, :now)
            ON CONFLICT (reporter_id, target_type, target_id) WHERE status = 'open'
            DO UPDATE SET status = report.status
            RETURNING id, created_at, (xmax = 0) AS created
            """;

    /**
     * Cada denuncia con lo denunciado, en una consulta. Lo denunciado está en una tabla distinta según el tipo: cada
     * rama del UNION ALL empieza por su target_type, así que en cada fila PostgreSQL solo ejecuta la suya. Con un LEFT
     * JOIN por tabla las miraba todas, y planificar tantos joins costaba más que ejecutarlos. Si no hay content (found
     * null) es que ya no existe. Una foto del álbum no se enseña hasta que termina el plan, como a todo el mundo.
     */
    private static final String PAGE = """
            SELECT r.id, r.target_type, r.target_id, r.reason, r.details, r.status, r.created_at, r.reviewed_at,
                   r.review_note, r.reporter_id, reporter.username AS reporter_username,
                   author.id AS author_id, author.username AS author_username,
                   COALESCE(author.status = 'suspended', false) AS author_banned,
                   content.found, content.text, content.photo_keys, content.photos_hidden
              FROM report r
              JOIN users reporter ON reporter.id = r.reporter_id
              LEFT JOIN users author ON author.id = r.target_author_id
              LEFT JOIN LATERAL (
                    SELECT true AS found, u.bio::text AS text, ARRAY[u.avatar_key] AS photo_keys,
                           false AS photos_hidden
                      FROM users u
                     WHERE r.target_type = 'user' AND u.id = r.target_id
                    UNION ALL
                    SELECT true, concat_ws(E'\\n', e.title, e.description), ARRAY[e.cover_key], false
                      FROM event e
                     WHERE r.target_type = 'event' AND e.id = r.target_id
                    UNION ALL
                    SELECT true, NULL, CASE WHEN e.ends_at <= now() THEN ARRAY[ph.storage_key] END, e.ends_at > now()
                      FROM photo ph
                      JOIN album a ON a.id = ph.album_id
                      JOIN event e ON e.id = a.event_id
                     WHERE r.target_type = 'photo' AND ph.id = r.target_id AND ph.status = 'ready'
                    UNION ALL
                    SELECT true, concat_ws(E'\\n', p.title, p.description),
                           ARRAY(SELECT x.storage_key
                                   FROM post_photo pp
                                   JOIN photo x ON x.id = pp.photo_id AND x.status = 'ready'
                                  WHERE pp.post_id = p.id
                                  ORDER BY pp.position), false
                      FROM post p
                     WHERE r.target_type = 'post' AND p.id = r.target_id
                    UNION ALL
                    SELECT true, c.body, NULL, false
                      FROM post_comment c
                     WHERE r.target_type = 'post_comment' AND c.id = r.target_id
              ) content ON true
             WHERE r.status = :status
            """;

    private static final String ORDER = " ORDER BY r.created_at, r.id LIMIT :limit";

    private final JdbcClient jdbc;

    @Override
    public ReportResult saveOrGetOpen(ReportCommand report, UUID targetAuthorId, Instant now) {
        return jdbc.sql(SAVE_OR_GET_OPEN)
                .param("reporterId", report.reporterId())
                .param("targetType", report.targetType().key())
                .param("targetId", report.targetId())
                .param("targetAuthorId", targetAuthorId)
                .param("reason", report.reason().key())
                .param("details", report.details())
                .param("now", timestamp(now))
                .query((rs, rowNum) -> new ReportResult(rs.getObject("id", UUID.class),
                        rs.getTimestamp("created_at").toInstant(), rs.getBoolean("created")))
                .single();
    }

    @Override
    public List<ReportEntry> findPage(ReportStatus status, @Nullable
    ReportCursor after, int limit) {
        var query = after == null
                ? jdbc.sql(PAGE + ORDER)
                : jdbc.sql(PAGE + " AND (r.created_at, r.id) > (:afterAt, :afterId)" + ORDER)
                        .param("afterAt", timestamp(after.createdAt()))
                        .param("afterId", after.id());
        return query.param("status", status.key())
                .param("limit", limit)
                .query(ReportPersistenceAdapter::mapEntry)
                .list();
    }

    @Override
    public Optional<ReportedTarget> findTarget(UUID reportId) {
        return jdbc.sql("SELECT target_type, target_id FROM report WHERE id = :id")
                .param("id", reportId)
                .query((rs, rowNum) -> target(rs))
                .optional();
    }

    @Override
    public Optional<UUID> findTargetAuthor(UUID reportId) {
        return jdbc.sql("SELECT target_author_id FROM report WHERE id = :id AND target_author_id IS NOT NULL")
                .param("id", reportId)
                .query(UUID.class)
                .optional();
    }

    @Override
    public List<UUID> lockOpenAgainst(UUID authorId) {
        return jdbc.sql("""
                SELECT id FROM report
                 WHERE target_author_id = :authorId AND status = 'open'
                 ORDER BY id
                   FOR UPDATE
                """)
                .param("authorId", authorId)
                .query(UUID.class)
                .list();
    }

    @Override
    public List<UUID> lockOpen(ReportedTarget target) {
        // Siempre en el mismo orden: dos moderadores a la vez no se bloquean entre ellos
        return jdbc.sql("""
                SELECT id FROM report
                 WHERE target_type = :type AND target_id = :targetId AND status = 'open'
                 ORDER BY id
                   FOR UPDATE
                """)
                .param("type", target.type().key())
                .param("targetId", target.id())
                .query(UUID.class)
                .list();
    }

    @Override
    public void close(Collection<UUID> reportIds, ReportStatus status, UUID moderatorId, @Nullable
    String note,
            Instant now) {
        jdbc.sql("""
                UPDATE report
                   SET status = :status, reviewed_by = :moderatorId, reviewed_at = :now, review_note = :note
                 WHERE id IN (:ids)
                """)
                .param("status", status.key())
                .param("moderatorId", moderatorId)
                .param("now", timestamp(now))
                .param("note", note)
                .param("ids", reportIds)
                .update();
    }

    private static ReportEntry mapEntry(ResultSet rs, int rowNum) throws SQLException {
        UUID authorId = rs.getObject("author_id", UUID.class);
        var author = authorId == null ? null : new ReportEntry.Person(authorId, rs.getString("author_username"));
        var content = author == null || !rs.getBoolean("found")
                ? null
                : new ReportEntry.Content(author, rs.getString("text"), photoKeys(rs.getArray("photo_keys")),
                        rs.getBoolean("photos_hidden"));
        return new ReportEntry(rs.getObject("id", UUID.class), target(rs),
                ReportReason.fromKey(rs.getString("reason")), rs.getString("details"),
                ReportStatus.fromKey(rs.getString("status")),
                new ReportEntry.Person(rs.getObject("reporter_id", UUID.class), rs.getString("reporter_username")),
                author, rs.getBoolean("author_banned"), content, instant(rs, "created_at"), instant(rs, "reviewed_at"),
                rs.getString("review_note"));
    }

    private static ReportedTarget target(ResultSet rs) throws SQLException {
        return new ReportedTarget(ReportTargetType.fromKey(rs.getString("target_type")),
                rs.getObject("target_id", UUID.class));
    }

    /** Sin las null: quien no tiene avatar o el plan sin portada. */
    private static List<String> photoKeys(@Nullable
    Array keys) throws SQLException {
        return keys == null
                ? List.of()
                : Arrays.stream((String[]) keys.getArray()).filter(Objects::nonNull).toList();
    }
}
