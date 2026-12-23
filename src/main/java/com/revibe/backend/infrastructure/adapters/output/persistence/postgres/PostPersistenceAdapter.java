package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;

import com.revibe.backend.application.ports.output.post.PostRepositoryPort;
import com.revibe.backend.domain.model.Post;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * post + post_photo con SQL a mano. Al editar se borran las fotos y se insertan en el nuevo orden, dentro de la
 * transacción del caso de uso; la FK de la portada es diferida y se comprueba al hacer commit.
 */
@Component
@RequiredArgsConstructor
public class PostPersistenceAdapter implements PostRepositoryPort {

    private static final String COLUMNS = """
            id, author_id, event_id, title, description, place_name, lat, lon, cover_photo_id, created_at, updated_at""";

    private final JdbcClient jdbc;

    @Override
    public Post save(Post post) {
        UUID id = post.getId() == null ? insert(post) : update(post);
        replacePhotos(id, post.getPhotoIds());
        return findById(id).orElseThrow();
    }

    private UUID insert(Post post) {
        return jdbc.sql("""
                INSERT INTO post (author_id, event_id, title, description, place_name, lat, lon, cover_photo_id)
                VALUES (:authorId, :eventId, :title, :description, :placeName, :lat, :lon, :coverPhotoId)
                RETURNING id
                """)
                .param("authorId", post.getAuthorId())
                .param("eventId", post.getEventId())
                .param("title", post.getTitle())
                .param("description", post.getDescription())
                .param("placeName", post.getPlaceName())
                .param("lat", post.getLat())
                .param("lon", post.getLon())
                .param("coverPhotoId", post.getCoverPhotoId())
                .query(UUID.class)
                .single();
    }

    private UUID update(Post post) {
        jdbc.sql("""
                UPDATE post
                   SET title = :title, description = :description, place_name = :placeName, lat = :lat, lon = :lon,
                       cover_photo_id = :coverPhotoId
                 WHERE id = :id
                """)
                .param("id", post.getId())
                .param("title", post.getTitle())
                .param("description", post.getDescription())
                .param("placeName", post.getPlaceName())
                .param("lat", post.getLat())
                .param("lon", post.getLon())
                .param("coverPhotoId", post.getCoverPhotoId())
                .update();
        return post.getId();
    }

    private void replacePhotos(UUID postId, List<UUID> photoIds) {
        jdbc.sql("DELETE FROM post_photo WHERE post_id = :postId").param("postId", postId).update();
        for (int position = 0; position < photoIds.size(); position++) {
            jdbc.sql("INSERT INTO post_photo (post_id, photo_id, position) VALUES (:postId, :photoId, :position)")
                    .param("postId", postId)
                    .param("photoId", photoIds.get(position))
                    .param("position", position)
                    .update();
        }
    }

    @Override
    public Optional<Post> findById(UUID postId) {
        return find(postId, "");
    }

    @Override
    public Optional<Post> findByIdForUpdate(UUID postId) {
        return find(postId, " FOR UPDATE");
    }

    /**
     * Primero la fila de post (bloqueándola si se pide) y luego sus fotos: con el bloqueo puesto, las fotos leídas son
     * las de la misma versión que la portada.
     */
    private Optional<Post> find(UUID postId, String lock) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM post WHERE id = :id" + lock)
                .param("id", postId)
                .query(PostPersistenceAdapter::mapWithoutPhotos)
                .optional()
                .map(post -> withPhotoIds(post, findPhotoIds(postId)));
    }

    /** Una fila de post, aún sin sus fotos (están en post_photo): se añaden con {@link #withPhotoIds}. */
    static Post mapWithoutPhotos(ResultSet rs, int rowNum) throws SQLException {
        return new Post(
                rs.getObject("id", UUID.class),
                rs.getObject("author_id", UUID.class),
                rs.getObject("event_id", UUID.class),
                rs.getString("title"),
                rs.getString("description"),
                rs.getString("place_name"),
                rs.getBigDecimal("lat"),
                rs.getBigDecimal("lon"),
                List.of(),
                rs.getObject("cover_photo_id", UUID.class),
                instant(rs, "created_at"),
                instant(rs, "updated_at"));
    }

    static Post withPhotoIds(Post post, List<UUID> photoIds) {
        return new Post(post.getId(), post.getAuthorId(), post.getEventId(), post.getTitle(), post.getDescription(),
                post.getPlaceName(),
                post.getLat(), post.getLon(), photoIds, post.getCoverPhotoId(), post.getCreatedAt(),
                post.getUpdatedAt());
    }

    private List<UUID> findPhotoIds(UUID postId) {
        return jdbc.sql("SELECT photo_id FROM post_photo WHERE post_id = :postId ORDER BY position")
                .param("postId", postId)
                .query(UUID.class)
                .list();
    }

    @Override
    public void delete(UUID postId) {
        // post_photo se va con ON DELETE CASCADE
        jdbc.sql("DELETE FROM post WHERE id = :id").param("id", postId).update();
    }
}
