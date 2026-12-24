package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.post.CommentStats;
import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.domain.exception.CommentNotFoundException;
import com.revibe.backend.domain.model.PostComment;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/** post_comment con SQL a mano. Paginación keyset por (created_at, id), del más antiguo al más reciente. */
@Component
@RequiredArgsConstructor
public class PostCommentPersistenceAdapter implements PostCommentRepositoryPort {

    private static final String COLUMNS = "c.id, c.post_id, c.author_id, c.parent_id, c.body, c.created_at";

    // Fuera autores no activos y bloqueos en cualquier sentido con quien mira
    private static final String VISIBLE = """
             FROM post_comment c
             JOIN users u ON u.id = c.author_id AND u.status = 'active'
            WHERE NOT EXISTS (SELECT 1 FROM user_block b
                               WHERE (b.blocker_id = c.author_id AND b.blocked_id = :viewer)
                                  OR (b.blocker_id = :viewer AND b.blocked_id = c.author_id))
            """;

    private static final String THREADS = " AND c.post_id = :of AND c.parent_id IS NULL";
    private static final String REPLIES = " AND c.parent_id = :of";
    private static final String ORDER = " ORDER BY c.created_at, c.id LIMIT :limit";

    // Solo cuenta las respuestas que se ven, con las mismas reglas que VISIBLE
    private static final String STATS = """
            SELECT t.id,
                   (SELECT count(*) FROM post_comment_like l WHERE l.comment_id = t.id) AS like_count,
                   EXISTS (SELECT 1 FROM post_comment_like l
                            WHERE l.comment_id = t.id AND l.user_id = :viewer) AS liked_by_me,
                   (SELECT count(*)""" + VISIBLE + """
             AND c.parent_id = t.id) AS reply_count
              FROM post_comment t
             WHERE t.id IN (:ids)
            """;

    private final JdbcClient jdbc;

    @Override
    public PostComment save(PostComment comment) {
        try {
            return jdbc.sql("""
                    INSERT INTO post_comment (post_id, author_id, parent_id, body)
                    VALUES (:postId, :authorId, :parentId, :body)
                    RETURNING id, post_id, author_id, parent_id, body, created_at
                    """)
                    .param("postId", comment.getPostId())
                    .param("authorId", comment.getAuthorId())
                    .param("parentId", comment.getParentId())
                    .param("body", comment.getBody())
                    .query(PostCommentPersistenceAdapter::map)
                    .single();
        } catch (DataIntegrityViolationException e) {
            // Han borrado el comentario entre que se leyó y se guarda la respuesta
            if (comment.isReply()) {
                throw new CommentNotFoundException();
            }
            throw e;
        }
    }

    @Override
    public Optional<PostComment> findById(UUID commentId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM post_comment c WHERE c.id = :id")
                .param("id", commentId)
                .query(PostCommentPersistenceAdapter::map)
                .optional();
    }

    @Override
    public Optional<PostComment> findVisible(UUID commentId, UUID viewerId) {
        return jdbc.sql("SELECT " + COLUMNS + VISIBLE + " AND c.id = :id")
                .param("id", commentId)
                .param("viewer", viewerId)
                .query(PostCommentPersistenceAdapter::map)
                .optional();
    }

    @Override
    public void delete(UUID commentId) {
        jdbc.sql("DELETE FROM post_comment WHERE id = :id").param("id", commentId).update();
    }

    @Override
    public List<PostComment> findPage(UUID postId, UUID viewerId, @Nullable
    PostCursor after, int limit) {
        return page(THREADS, postId, viewerId, after, limit);
    }

    @Override
    public List<PostComment> findReplies(UUID parentId, UUID viewerId, @Nullable
    PostCursor after, int limit) {
        return page(REPLIES, parentId, viewerId, after, limit);
    }

    @Override
    public void like(UUID commentId, UUID userId) {
        try {
            // ON CONFLICT: dos likes a la vez del mismo usuario dejan uno, sin error
            jdbc.sql("""
                    INSERT INTO post_comment_like (comment_id, user_id) VALUES (:commentId, :userId)
                    ON CONFLICT DO NOTHING
                    """).param("commentId", commentId).param("userId", userId).update();
        } catch (DataIntegrityViolationException e) {
            throw new CommentNotFoundException();
        }
    }

    @Override
    public void unlike(UUID commentId, UUID userId) {
        jdbc.sql("DELETE FROM post_comment_like WHERE comment_id = :commentId AND user_id = :userId")
                .param("commentId", commentId)
                .param("userId", userId)
                .update();
    }

    @Override
    public Map<UUID, CommentStats> findStats(Collection<UUID> commentIds, UUID viewerId) {
        Map<UUID, CommentStats> stats = new HashMap<>();
        // Un IN () vacío es SQL no válido: sin ids no hace falta ir a la base de datos
        if (commentIds.isEmpty()) {
            return stats;
        }
        jdbc.sql(STATS).param("ids", commentIds).param("viewer", viewerId).query(rs -> {
            stats.put(rs.getObject("id", UUID.class), new CommentStats(rs.getLong("like_count"),
                    rs.getBoolean("liked_by_me"), rs.getLong("reply_count")));
        });
        return stats;
    }

    private List<PostComment> page(String filter, UUID of, UUID viewerId, @Nullable
    PostCursor after, int limit) {
        String select = "SELECT " + COLUMNS + VISIBLE + filter;
        var query = after == null
                ? jdbc.sql(select + ORDER)
                : jdbc.sql(select + " AND (c.created_at, c.id) > (:afterAt, :afterId)" + ORDER)
                        .param("afterAt", timestamp(after.createdAt()))
                        .param("afterId", after.id());
        return query.param("of", of)
                .param("viewer", viewerId)
                .param("limit", limit)
                .query(PostCommentPersistenceAdapter::map)
                .list();
    }

    private static PostComment map(ResultSet rs, int rowNum) throws SQLException {
        return new PostComment(rs.getObject("id", UUID.class), rs.getObject("post_id", UUID.class),
                rs.getObject("author_id", UUID.class), rs.getObject("parent_id", UUID.class), rs.getString("body"),
                instant(rs, "created_at"));
    }
}
