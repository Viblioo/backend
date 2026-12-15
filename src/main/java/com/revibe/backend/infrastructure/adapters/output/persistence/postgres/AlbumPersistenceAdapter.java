package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.album.AlbumRepositoryPort;
import com.revibe.backend.domain.model.Album;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** album con SQL a mano, como Tricount. Las columnas unlock_at y visibility de V5 no se usan. */
@Component
@RequiredArgsConstructor
public class AlbumPersistenceAdapter implements AlbumRepositoryPort {

    private static final String INSERT_IF_ABSENT = """
            INSERT INTO album (event_id, created_at) VALUES (:eventId, :createdAt)
            ON CONFLICT (event_id) DO NOTHING
            """;

    private final JdbcClient jdbc;

    @Override
    public Album save(Album album) {
        insertIfAbsent(album.getEventId(), album.getCreatedAt());
        return findByEventId(album.getEventId()).orElseThrow();
    }

    @Override
    public Optional<Album> findByEventId(UUID eventId) {
        return jdbc.sql("SELECT id, event_id, created_at FROM album WHERE event_id = :eventId")
                .param("eventId", eventId)
                .query(AlbumPersistenceAdapter::map)
                .optional();
    }

    @Override
    public Album lockOrCreate(UUID eventId, Instant now) {
        insertIfAbsent(eventId, now);
        return jdbc.sql("SELECT id, event_id, created_at FROM album WHERE event_id = :eventId FOR UPDATE")
                .param("eventId", eventId)
                .query(AlbumPersistenceAdapter::map)
                .single();
    }

    private void insertIfAbsent(UUID eventId, Instant createdAt) {
        jdbc.sql(INSERT_IF_ABSENT)
                .param("eventId", eventId)
                .param("createdAt", timestamp(createdAt != null ? createdAt : Instant.now()))
                .update();
    }

    private static Album map(ResultSet rs, int rowNum) throws SQLException {
        return new Album(rs.getObject("id", UUID.class), rs.getObject("event_id", UUID.class),
                instant(rs, "created_at"));
    }
}
