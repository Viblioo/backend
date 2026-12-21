package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.post.PostLikePort;
import com.revibe.backend.application.ports.output.post.PostStats;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** post_like con SQL a mano. Los recuentos se calculan al leer con los índices de post_like y post_comment. */
@Component
@RequiredArgsConstructor
public class PostLikeAdapter implements PostLikePort {

    private static final String STATS = """
            SELECT p.id,
                   (SELECT count(*) FROM post_like l WHERE l.post_id = p.id) AS like_count,
                   (SELECT count(*) FROM post_comment c WHERE c.post_id = p.id) AS comment_count,
                   EXISTS (SELECT 1 FROM post_like l WHERE l.post_id = p.id AND l.user_id = :viewer) AS liked_by_me
              FROM post p
             WHERE p.id IN (:ids)
            """;

    private final JdbcClient jdbc;

    @Override
    public boolean like(UUID postId, UUID userId) {
        // ON CONFLICT: dos likes a la vez del mismo usuario dejan uno, sin error
        return jdbc.sql("INSERT INTO post_like (post_id, user_id) VALUES (:postId, :userId) ON CONFLICT DO NOTHING")
                .param("postId", postId)
                .param("userId", userId)
                .update() == 1;
    }

    @Override
    public boolean unlike(UUID postId, UUID userId) {
        return jdbc.sql("DELETE FROM post_like WHERE post_id = :postId AND user_id = :userId")
                .param("postId", postId)
                .param("userId", userId)
                .update() == 1;
    }

    @Override
    public Map<UUID, PostStats> findStats(Collection<UUID> postIds, UUID viewerId) {
        Map<UUID, PostStats> stats = new HashMap<>();
        // Un IN () vacío es SQL no válido: sin ids no hace falta ir a la base de datos
        if (postIds.isEmpty()) {
            return stats;
        }
        jdbc.sql(STATS).param("ids", postIds).param("viewer", viewerId).query(rs -> {
            stats.put(rs.getObject("id", UUID.class), new PostStats(rs.getLong("like_count"),
                    rs.getLong("comment_count"), rs.getBoolean("liked_by_me")));
        });
        return stats;
    }
}
