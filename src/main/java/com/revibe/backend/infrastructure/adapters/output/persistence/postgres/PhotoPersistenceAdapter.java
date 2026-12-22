package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.album.PhotoRepositoryPort;
import com.revibe.backend.domain.model.MediaType;
import com.revibe.backend.domain.model.Photo;
import com.revibe.backend.domain.model.PhotoStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** photo con SQL a mano. El status y media_type van en minúsculas en la BD (dbValue). */
@Component
@RequiredArgsConstructor
public class PhotoPersistenceAdapter implements PhotoRepositoryPort {

    private static final String COLUMNS = """
            id, album_id, uploader_id, storage_key, content_type, size_bytes, width, height, blur_hash, status,
            like_count, comment_count, created_at, uploaded_at, media_type, duration_ms, poster_key, captured_at""";

    private final JdbcClient jdbc;

    @Override
    public void saveAll(List<Photo> photos) {
        for (Photo photo : photos) {
            jdbc.sql("""
                    INSERT INTO photo (id, album_id, uploader_id, storage_key, content_type, size_bytes, status,
                                       created_at, media_type, duration_ms, poster_key, captured_at)
                    VALUES (:id, :albumId, :uploaderId, :storageKey, :contentType, :sizeBytes, :status, :createdAt,
                            :mediaType, :durationMs, :posterKey, :capturedAt)
                    """)
                    .param("id", photo.getId())
                    .param("albumId", photo.getAlbumId())
                    .param("uploaderId", photo.getUploaderId())
                    .param("storageKey", photo.getStorageKey())
                    .param("contentType", photo.getContentType())
                    .param("sizeBytes", Math.toIntExact(photo.getSizeBytes()))
                    .param("status", photo.getStatus().dbValue())
                    .param("createdAt", timestamp(photo.getCreatedAt()))
                    .param("mediaType", photo.getMediaType().dbValue())
                    .param("durationMs", photo.getDurationMs())
                    .param("posterKey", photo.getPosterKey())
                    .param("capturedAt", timestamp(photo.getCapturedAt()))
                    .update();
        }
    }

    @Override
    public Optional<Photo> findById(UUID photoId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM photo WHERE id = :id")
                .param("id", photoId)
                .query(PhotoPersistenceAdapter::map)
                .optional();
    }

    @Override
    public List<Photo> findAllByIds(Collection<UUID> photoIds) {
        // Un IN () vacío es SQL no válido: sin ids no hace falta ir a la base de datos
        if (photoIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT " + COLUMNS + " FROM photo WHERE id IN (:ids)")
                .param("ids", List.copyOf(photoIds))
                .query(PhotoPersistenceAdapter::map)
                .list();
    }

    @Override
    public void update(Photo photo) {
        jdbc.sql("""
                UPDATE photo
                   SET status = :status, width = :width, height = :height, blur_hash = :blurHash,
                       uploaded_at = :uploadedAt, duration_ms = :durationMs
                 WHERE id = :id
                """)
                .param("id", photo.getId())
                .param("status", photo.getStatus().dbValue())
                .param("width", photo.getWidth())
                .param("height", photo.getHeight())
                .param("blurHash", photo.getBlurHash())
                .param("uploadedAt", timestamp(photo.getUploadedAt()))
                .param("durationMs", photo.getDurationMs())
                .update();
    }

    @Override
    public int countPendingByUploader(UUID albumId, UUID uploaderId, Instant createdAfter) {
        return jdbc.sql("""
                SELECT count(*) FROM photo
                 WHERE album_id = :albumId AND uploader_id = :uploaderId
                   AND status = 'processing' AND created_at > :createdAfter
                """)
                .param("albumId", albumId)
                .param("uploaderId", uploaderId)
                .param("createdAfter", timestamp(createdAfter))
                .query(Integer.class)
                .single();
    }

    @Override
    public List<Photo> findAbandoned(Instant createdBefore, int limit) {
        return jdbc.sql("SELECT " + COLUMNS + """
                 FROM photo
                WHERE status = 'processing' AND created_at < :createdBefore
                ORDER BY created_at
                LIMIT :limit
                """)
                .param("createdBefore", timestamp(createdBefore))
                .param("limit", limit)
                .query(PhotoPersistenceAdapter::map)
                .list();
    }

    @Override
    public void deleteAll(Collection<UUID> photoIds) {
        if (photoIds.isEmpty()) {
            return;
        }
        // Solo borra subidas sin confirmar: una foto que llegó a estar lista nunca se borra físicamente aquí
        jdbc.sql("DELETE FROM photo WHERE id IN (:ids) AND status = 'processing'")
                .param("ids", List.copyOf(photoIds))
                .update();
    }

    private static Photo map(ResultSet rs, int rowNum) throws SQLException {
        return new Photo(
                rs.getObject("id", UUID.class),
                rs.getObject("album_id", UUID.class),
                rs.getObject("uploader_id", UUID.class),
                rs.getString("storage_key"),
                rs.getString("content_type"),
                rs.getLong("size_bytes"),
                rs.getObject("width", Integer.class),
                rs.getObject("height", Integer.class),
                rs.getString("blur_hash"),
                PhotoStatus.fromDb(rs.getString("status")),
                rs.getInt("like_count"),
                rs.getInt("comment_count"),
                instant(rs, "created_at"),
                instant(rs, "uploaded_at"),
                MediaType.fromDb(rs.getString("media_type")),
                rs.getObject("duration_ms", Integer.class),
                rs.getString("poster_key"),
                instant(rs, "captured_at"));
    }
}
