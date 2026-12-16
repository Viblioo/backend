package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.input.moderation.ReportCommand;
import com.revibe.backend.application.ports.input.moderation.ReportResult;
import com.revibe.backend.application.ports.output.moderation.ReportRepositoryPort;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
            INSERT INTO report (reporter_id, target_type, target_id, reason, details, created_at)
            VALUES (:reporterId, :targetType, :targetId, :reason, :details, :now)
            ON CONFLICT (reporter_id, target_type, target_id) WHERE status = 'open'
            DO UPDATE SET status = report.status
            RETURNING id, created_at, (xmax = 0) AS created
            """;

    private final JdbcClient jdbc;

    @Override
    public ReportResult saveOrGetOpen(ReportCommand report, Instant now) {
        return jdbc.sql(SAVE_OR_GET_OPEN)
                .param("reporterId", report.reporterId())
                .param("targetType", report.targetType().key())
                .param("targetId", report.targetId())
                .param("reason", report.reason().key())
                .param("details", report.details())
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query((rs, rowNum) -> new ReportResult(rs.getObject("id", UUID.class),
                        rs.getTimestamp("created_at").toInstant(), rs.getBoolean("created")))
                .single();
    }
}
