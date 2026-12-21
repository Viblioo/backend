package com.revibe.backend.infrastructure.adapters.output.persistence.neo4j;

import static org.assertj.core.api.Assertions.assertThat;

import com.revibe.backend.application.ports.output.outbox.GraphSyncPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.domain.model.Follow;
import com.revibe.backend.domain.model.Friendship;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.UserBlock;
import com.revibe.backend.support.IntegrationTest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Eventos sociales aplicados contra el Neo4j real. Se llama a apply() con eventos hechos a mano en vez de procesar
 * graph_outbox, para no tocar los eventos pendientes de la BD de desarrollo.
 */
class GraphSyncSocialIntegrationTest extends IntegrationTest {

    @Autowired
    private GraphSyncPort graph;
    @Autowired
    private FollowRepositoryPort follows;
    @Autowired
    private FriendshipRepositoryPort friendships;
    @Autowired
    private UserBlockRepositoryPort blocks;
    @Autowired
    private Neo4jClient neo4j;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> createdUsers = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(id -> {
            neo4j.query("MATCH (u:User {id: $id}) DETACH DELETE u").bind(id.toString()).to("id").run();
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    @Test
    void followIsAddedAndRemoved() {
        UUID a = user();
        UUID b = user();
        String payload = "{\"followerId\":\"%s\",\"followedId\":\"%s\"}".formatted(a, b);

        follows.save(Follow.of(a, b));
        graph.apply(event(OutboxEventType.FOLLOW_ADDED, payload));
        graph.apply(event(OutboxEventType.FOLLOW_ADDED, payload)); // idempotente
        assertThat(relations(a, b, "FOLLOWS")).isEqualTo(1);
        assertThat(relations(b, a, "FOLLOWS")).isZero();

        follows.delete(a, b);
        graph.apply(event(OutboxEventType.FOLLOW_REMOVED, payload));
        assertThat(relations(a, b, "FOLLOWS")).isZero();
    }

    @Test
    void staleFollowAddedDoesNotRecreateARemovedFollow() {
        // Un FOLLOW_ADDED antiguo que se aplica después del unfollow: manda PostgreSQL, no se crea
        UUID a = user();
        UUID b = user();

        graph.apply(event(OutboxEventType.FOLLOW_ADDED,
                "{\"followerId\":\"%s\",\"followedId\":\"%s\"}".formatted(a, b)));

        assertThat(relations(a, b, "FOLLOWS")).isZero();
    }

    @Test
    void friendshipIsAddedOnceAndRemoved() {
        UUID a = user();
        UUID b = user();
        Friendship f = Friendship.between(a, b);
        String payload = "{\"userA\":\"%s\",\"userB\":\"%s\"}".formatted(f.userA(), f.userB());

        friendships.save(f);
        graph.apply(event(OutboxEventType.FRIEND_ADDED, payload));
        graph.apply(event(OutboxEventType.FRIEND_ADDED, payload));
        assertThat(undirectedRelations(a, b, "FRIENDS_WITH")).isEqualTo(1);

        friendships.delete(a, b);
        graph.apply(event(OutboxEventType.FRIEND_REMOVED, payload));
        assertThat(undirectedRelations(a, b, "FRIENDS_WITH")).isZero();
    }

    @Test
    void blockIsAddedAndRemoved() {
        UUID a = user();
        UUID b = user();
        String payload = "{\"blockerId\":\"%s\",\"blockedId\":\"%s\"}".formatted(a, b);

        blocks.save(UserBlock.of(a, b));
        graph.apply(event(OutboxEventType.USER_BLOCKED, payload));
        assertThat(relations(a, b, "BLOCKED")).isEqualTo(1);

        blocks.delete(a, b);
        graph.apply(event(OutboxEventType.USER_UNBLOCKED, payload));
        assertThat(relations(a, b, "BLOCKED")).isZero();
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String name = "g_" + id.toString().replace("-", "").substring(20);
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, ?, 'x', 'Test', DATE '2000-01-01', 'active')
                """, id, name, name + "@example.com");
        createdUsers.add(id);
        return id;
    }

    private static OutboxEvent event(OutboxEventType type, String payload) {
        return new OutboxEvent(1L, type, payload, Instant.now(), null, 0, null);
    }

    private long relations(UUID from, UUID to, String type) {
        return count("MATCH (:User {id: $from})-[r:" + type + "]->(:User {id: $to}) RETURN count(r) AS n", from, to);
    }

    private long undirectedRelations(UUID a, UUID b, String type) {
        return count("MATCH (:User {id: $from})-[r:" + type + "]-(:User {id: $to}) RETURN count(r) AS n", a, b);
    }

    private long count(String cypher, UUID from, UUID to) {
        return neo4j.query(cypher)
                .bind(from.toString())
                .to("from")
                .bind(to.toString())
                .to("to")
                .fetchAs(Long.class)
                .one()
                .orElse(0L);
    }
}
