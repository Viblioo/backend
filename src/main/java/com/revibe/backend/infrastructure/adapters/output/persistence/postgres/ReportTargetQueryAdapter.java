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
            SELECT p.uploader_id AS author_id, a.event_id
              FROM photo p
              JOIN album a ON a.id = p.album_id
             WHERE p.id = :id AND p.status = 'ready'
            """;

    private final JdbcClient jdbc;

    @Override
    public Optional<ReportTarget> findPhoto(UUID photoId) {
        return jdbc.sql(PHOTO)
                .param("id", photoId)
                .query((rs, rowNum) -> new ReportTarget(rs.getObject("author_id", UUID.class),
                        rs.getObject("event_id", UUID.class)))
                .optional();
    }
}
