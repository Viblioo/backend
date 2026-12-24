package com.revibe.backend.infrastructure.adapters.output.persistence.postgres;

import com.revibe.backend.application.ports.output.discovery.PostDiscoveryQueryPort;
import com.revibe.backend.domain.model.Post;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PostDiscoveryQueryAdapter implements PostDiscoveryQueryPort {

    // Un like vale 1 y cada persona que comenta 2; no cuentan los del autor. El doble si le sigue alguien a quien sigo,
    // y cada semana que pasa pesa menos
    private static final String EXPLORE = """
            SELECT p.*, ARRAY(SELECT pp.photo_id FROM post_photo pp
                               WHERE pp.post_id = p.id ORDER BY pp.position) AS photo_ids
              FROM post p
              JOIN users u ON u.id = p.author_id AND u.status = 'active' AND NOT u.is_private
             WHERE p.created_at > :since
               AND p.author_id <> :viewer
               AND NOT EXISTS (SELECT 1 FROM follow f
                                WHERE f.follower_id = :viewer AND f.followed_id = p.author_id)
               AND NOT EXISTS (SELECT 1 FROM user_block b
                                WHERE (b.blocker_id = p.author_id AND b.blocked_id = :viewer)
                                   OR (b.blocker_id = :viewer AND b.blocked_id = p.author_id))
               AND EXISTS (SELECT 1 FROM post_photo pp JOIN photo ph ON ph.id = pp.photo_id
                            WHERE pp.post_id = p.id AND ph.status = 'ready')
             ORDER BY (1 + (SELECT count(*) FROM post_like l
                             WHERE l.post_id = p.id AND l.user_id <> p.author_id)
                         + 2 * (SELECT count(DISTINCT c.author_id) FROM post_comment c
                                 WHERE c.post_id = p.id AND c.author_id <> p.author_id))
                      * CASE WHEN EXISTS (SELECT 1 FROM follow mine
                                            JOIN follow theirs ON theirs.follower_id = mine.followed_id
                                           WHERE mine.follower_id = :viewer AND theirs.followed_id = p.author_id)
                             THEN 2 ELSE 1 END
                      / (1 + extract(epoch FROM CAST(:now AS timestamptz) - p.created_at) / 604800) DESC,
                      p.id
             OFFSET :offset LIMIT :limit
            """;

    private final JdbcClient jdbc;

    @Override
    public List<Post> findExplore(UUID viewerId, Instant since, Instant now, int offset, int limit) {
        return jdbc.sql(EXPLORE)
                .param("viewer", viewerId)
                .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .param("offset", offset)
                .param("limit", limit)
                .query((rs, row) -> PostPersistenceAdapter.withPhotoIds(
                        PostPersistenceAdapter.mapWithoutPhotos(rs, row),
                        List.of((UUID[]) rs.getArray("photo_ids").getArray())))
                .list();
    }
}
