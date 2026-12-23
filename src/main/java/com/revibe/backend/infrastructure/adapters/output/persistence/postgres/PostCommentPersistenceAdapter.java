package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.domain.exception.CommentNotFoundException;
import com.revibe.backend.domain.model.PostComment;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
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
    public Map<UUID, Long> countReplies(Collection<UUID> parentIds, UUID viewerId) {
        if (parentIds.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql("SELECT c.parent_id, count(*) AS replies" + VISIBLE
                + " AND c.parent_id IN (:ids) GROUP BY c.parent_id")
                .param("ids", parentIds)
                .param("viewer", viewerId)
                .query((rs, rowNum) -> Map.entry(rs.getObject("parent_id", UUID.class), rs.getLong("replies")))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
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
