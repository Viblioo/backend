package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.album.GalleryCursor;
import com.revibe.backend.application.ports.output.album.PhotoQueryPort;
import com.revibe.backend.application.ports.output.album.PhotoSummary;
import com.revibe.backend.application.ports.output.user.PublicUser;
import com.revibe.backend.domain.model.MediaType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/** La galería: photo con quien la subió y si quien mira le ha dado like. Paginación keyset por (uploaded_at, id). */
@Component
@RequiredArgsConstructor
public class PhotoQueryAdapter implements PhotoQueryPort {

    private static final String SELECT = """
            SELECT p.id, p.storage_key, p.width, p.height, p.blur_hash, p.like_count, p.comment_count,
                   p.uploaded_at, p.media_type, p.duration_ms, p.poster_key,
                   u.id AS user_id, u.username, u.first_name, u.last_name, u.avatar_key, u.bio, u.is_private,
                   EXISTS (SELECT 1 FROM photo_like l WHERE l.photo_id = p.id AND l.user_id = :viewer) AS liked_by_me
              FROM photo p
              JOIN users u ON u.id = p.uploader_id
             WHERE p.album_id = :albumId AND p.status = 'ready'
            """;

    private static final String ORDER = " ORDER BY p.uploaded_at DESC, p.id DESC LIMIT :limit";

    private final JdbcClient jdbc;

    @Override
    public List<PhotoSummary> findGallery(UUID albumId, UUID viewerId, @Nullable
    GalleryCursor after, int limit) {
        if (after == null) {
            return jdbc.sql(SELECT + ORDER)
                    .param("albumId", albumId)
                    .param("viewer", viewerId)
                    .param("limit", limit)
                    .query(PhotoQueryAdapter::map)
                    .list();
        }
        return jdbc.sql(SELECT + " AND (p.uploaded_at, p.id) < (:afterAt, :afterId)" + ORDER)
                .param("albumId", albumId)
                .param("viewer", viewerId)
                .param("afterAt", timestamp(after.uploadedAt()))
                .param("afterId", after.id())
                .param("limit", limit)
                .query(PhotoQueryAdapter::map)
                .list();
    }

    @Override
    public int countReady(UUID albumId) {
        return jdbc.sql("SELECT count(*) FROM photo WHERE album_id = :albumId AND status = 'ready'")
                .param("albumId", albumId)
                .query(Integer.class)
                .single();
    }

    private static PhotoSummary map(ResultSet rs, int rowNum) throws SQLException {
        PublicUser uploader = new PublicUser(rs.getObject("user_id", UUID.class), rs.getString("username"),
                rs.getString("first_name"), rs.getString("last_name"), rs.getString("avatar_key"),
                rs.getString("bio"), rs.getBoolean("is_private"));
        return new PhotoSummary(rs.getObject("id", UUID.class), uploader, rs.getString("storage_key"),
                rs.getInt("width"), rs.getInt("height"), rs.getString("blur_hash"), rs.getInt("like_count"),
                rs.getInt("comment_count"), rs.getBoolean("liked_by_me"), instant(rs, "uploaded_at"),
                MediaType.fromDb(rs.getString("media_type")), rs.getObject("duration_ms", Integer.class),
                rs.getString("poster_key"));
    }
}
