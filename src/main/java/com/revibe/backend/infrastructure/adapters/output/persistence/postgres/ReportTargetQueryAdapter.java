package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.moderation.ReportTarget;
import com.revibe.backend.application.ports.output.moderation.ReportTargetQueryPort;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** De quién es y de qué plan es cada cosa que se puede denunciar. */
@Component
@RequiredArgsConstructor
public class ReportTargetQueryAdapter implements ReportTargetQueryPort {

    private static final String PHOTO = """
            SELECT p.uploader_id AS author_id, a.event_id, CAST(NULL AS uuid) AS photo_id
              FROM photo p
              JOIN album a ON a.id = p.album_id
             WHERE p.id = :id AND p.status = 'ready'
            """;

    private static final String COMMENT = """
            SELECT c.author_id, COALESCE(c.event_id, a.event_id) AS event_id, c.photo_id
              FROM comment c
              LEFT JOIN photo p ON p.id = c.photo_id
              LEFT JOIN album a ON a.id = p.album_id
             WHERE c.id = :id AND c.deleted_at IS NULL
               AND (c.photo_id IS NULL OR p.status = 'ready')
            """;

    private final JdbcClient jdbc;

    @Override
    public Optional<ReportTarget> findPhoto(UUID photoId) {
        return find(PHOTO, photoId);
    }

    @Override
    public Optional<ReportTarget> findComment(UUID commentId) {
        return find(COMMENT, commentId);
    }

    private Optional<ReportTarget> find(String sql, UUID id) {
        return jdbc.sql(sql)
                .param("id", id)
                .query((rs, rowNum) -> new ReportTarget(rs.getObject("author_id", UUID.class),
                        rs.getObject("event_id", UUID.class), rs.getObject("photo_id", UUID.class)))
                .optional();
    }
}
