package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.instant;
import static com.revibe.backend.infrastructure.adapters.output.persistence.postgres.ExpensePersistenceAdapter.timestamp;

import com.revibe.backend.application.ports.output.post.PostCommentRepositoryPort;
import com.revibe.backend.application.ports.output.post.PostCursor;
import com.revibe.backend.domain.model.PostComment;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/** post_comment con SQL a mano. Paginación keyset por (created_at, id), del más antiguo al más reciente. */
@Component
@RequiredArgsConstructor
public class PostCommentPersistenceAdapter implements PostCommentRepositoryPort {

    private static final String COLUMNS = "c.id, c.post_id, c.author_id, c.body, c.created_at";

    // Fuera autores no activos y bloqueos en cualquier sentido con quien mira
    private static final String PAGE = "SELECT " + COLUMNS + """
             FROM post_comment c
             JOIN users u ON u.id = c.author_id AND u.status = 'active'
            WHERE c.post_id = :postId
              AND NOT EXISTS (SELECT 1 FROM user_block b
                               WHERE (b.blocker_id = c.author_id AND b.blocked_id = :viewer)
                                  OR (b.blocker_id = :viewer AND b.blocked_id = c.author_id))
            """;

    private static final String ORDER = " ORDER BY c.created_at, c.id LIMIT :limit";

    private final JdbcClient jdbc;

    @Override
    public PostComment save(PostComment comment) {
        return jdbc.sql("""
                INSERT INTO post_comment (post_id, author_id, body)
                VALUES (:postId, :authorId, :body)
                RETURNING id, post_id, author_id, body, created_at
                """)
                .param("postId", comment.getPostId())
                .param("authorId", comment.getAuthorId())
                .param("body", comment.getBody())
                .query(PostCommentPersistenceAdapter::map)
                .single();
    }

    @Override
    public Optional<PostComment> findById(UUID commentId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM post_comment c WHERE c.id = :id")
                .param("id", commentId)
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
        var query = after == null
                ? jdbc.sql(PAGE + ORDER)
                : jdbc.sql(PAGE + " AND (c.created_at, c.id) > (:afterAt, :afterId)" + ORDER)
                        .param("afterAt", timestamp(after.createdAt()))
                        .param("afterId", after.id());
        return query.param("postId", postId)
                .param("viewer", viewerId)
                .param("limit", limit)
                .query(PostCommentPersistenceAdapter::map)
                .list();
    }

    private static PostComment map(ResultSet rs, int rowNum) throws SQLException {
        return new PostComment(rs.getObject("id", UUID.class), rs.getObject("post_id", UUID.class),
                rs.getObject("author_id", UUID.class), rs.getString("body"), instant(rs, "created_at"));
    }
}
