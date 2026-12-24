package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.application.ports.output.post.PostQueryPort;
import com.revibe.backend.domain.model.Post;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/**
 * La feed y las publicaciones de un usuario: una consulta para la página de post y otra para las fotos de todas ellas.
 * Paginación keyset por (created_at, id).
 */
@Component
@RequiredArgsConstructor
public class PostQueryAdapter implements PostQueryPort {

    // Las de quien sigue el usuario y las suyas. Seguir a una cuenta privada ya implica que aceptó la solicitud.
    // Fuera autores no activos, bloqueos en cualquier sentido y publicaciones sin ninguna foto visible.
    private static final String FEED = """
            SELECT p.*
              FROM post p
              JOIN users u ON u.id = p.author_id AND u.status = 'active'
             WHERE (p.author_id = :viewer
                    OR EXISTS (SELECT 1 FROM follow f WHERE f.follower_id = :viewer AND f.followed_id = p.author_id))
               AND NOT EXISTS (SELECT 1 FROM user_block b
                                WHERE (b.blocker_id = p.author_id AND b.blocked_id = :viewer)
                                   OR (b.blocker_id = :viewer AND b.blocked_id = p.author_id))
               AND EXISTS (SELECT 1 FROM post_photo pp JOIN photo ph ON ph.id = pp.photo_id
                            WHERE pp.post_id = p.id AND ph.status = 'ready')
            """;

    // Las de un autor; usa idx_post_author_created. Quién puede verlas lo decide PostAccess.
    private static final String BY_AUTHOR = """
            SELECT p.*
              FROM post p
             WHERE p.author_id = :author
               AND EXISTS (SELECT 1 FROM post_photo pp JOIN photo ph ON ph.id = pp.photo_id
                            WHERE pp.post_id = p.id AND ph.status = 'ready')
            """;

    private static final String AFTER = " AND (p.created_at, p.id) < (:afterAt, :afterId)";
    private static final String ORDER = " ORDER BY p.created_at DESC, p.id DESC LIMIT :limit";

    private final JdbcClient jdbc;

    @Override
    public List<Post> findFeed(UUID viewerId, @Nullable
    PostCursor after, int limit) {
        return findPage(FEED, "viewer", viewerId, after, limit);
    }

    @Override
    public List<Post> findByAuthor(UUID authorId, @Nullable
    PostCursor after, int limit) {
        return findPage(BY_AUTHOR, "author", authorId, after, limit);
    }

    private List<Post> findPage(String select, String userParam, UUID userId, @Nullable
    PostCursor after, int limit) {
        var query = after == null
                ? jdbc.sql(select + ORDER)
                : jdbc.sql(select + AFTER + ORDER)
                        .param("afterAt", timestamp(after.createdAt()))
                        .param("afterId", after.id());
        List<Post> posts = query.param(userParam, userId)
                .param("limit", limit)
                .query(PostPersistenceAdapter::mapWithoutPhotos)
                .list();
        return withPhotoIds(posts);
    }

    private List<Post> withPhotoIds(List<Post> posts) {
        // Un IN () vacío es SQL no válido: sin publicaciones no hace falta ir a la base de datos
        if (posts.isEmpty()) {
            return posts;
        }
        Map<UUID, List<UUID>> photoIds = new HashMap<>();
        jdbc.sql("SELECT post_id, photo_id FROM post_photo WHERE post_id IN (:ids) ORDER BY post_id, position")
                .param("ids", posts.stream().map(Post::getId).toList())
                .query(rs -> {
                    photoIds.computeIfAbsent(rs.getObject("post_id", UUID.class), id -> new ArrayList<>())
                            .add(rs.getObject("photo_id", UUID.class));
                });
        return posts.stream()
                .map(post -> PostPersistenceAdapter.withPhotoIds(post,
                        List.copyOf(photoIds.getOrDefault(post.getId(), List.of()))))
                .toList();
    }
}
