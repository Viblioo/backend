package com.revibe.backend.support;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Personas y planes para los tests de recomendaciones. Cada relación se guarda en PostgreSQL y en Neo4j, como acaba
 * tras procesar el outbox. Al terminar hay que llamar a {@link #cleanUp()}.
 */
public class DiscoveryData {

    public static final String ADULT = "2000-01-01";

    private final JdbcTemplate jdbc;
    private final Neo4jClient neo4j;
    private final List<UUID> users = new ArrayList<>();
    private final List<UUID> events = new ArrayList<>();

    public DiscoveryData(JdbcTemplate jdbc, Neo4jClient neo4j) {
        this.jdbc = jdbc;
        this.neo4j = neo4j;
    }

    public void cleanUp() {
        events.forEach(id -> {
            graph("MATCH (e:Event {id: $id}) DETACH DELETE e", Map.of("id", id.toString()));
            jdbc.update("DELETE FROM event WHERE id = ?", id);
        });
        users.forEach(id -> {
            graph("MATCH (u:User {id: $id}) DETACH DELETE u", Map.of("id", id.toString()));
            jdbc.update("DELETE FROM graph_outbox WHERE payload::text LIKE ?", "%" + id + "%");
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        });
    }

    public UUID user() {
        return user(ADULT);
    }

    public UUID user(String birthDate) {
        UUID id = UUID.randomUUID();
        String username = "d" + id.toString().replace("-", "").substring(0, 20);
        jdbc.update("""
                INSERT INTO users (id, username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, ?, 'x', 'Test', ?::date, 'active')
                """, id, username, username + "@example.com", birthDate);
        users.add(id);
        graph("CREATE (:User {id: $id})", Map.of("id", id.toString()));
        return id;
    }

    public void makePrivate(UUID user) {
        jdbc.update("UPDATE users SET is_private = true WHERE id = ?", user);
    }

    public void suspend(UUID user) {
        jdbc.update("UPDATE users SET status = 'suspended' WHERE id = ?", user);
    }

    public void follow(UUID follower, UUID followed) {
        jdbc.update("INSERT INTO follow (follower_id, followed_id) VALUES (?, ?)", follower, followed);
        relate(follower, "FOLLOWS", "User", followed);
    }

    /** Se siguen mutuamente. */
    public void befriend(UUID a, UUID b) {
        follow(a, b);
        follow(b, a);
        jdbc.update("INSERT INTO friendship (user_a, user_b) VALUES (LEAST(?, ?), GREATEST(?, ?))", a, b, a, b);
        relate(a, "FRIENDS_WITH", "User", b);
    }

    public void block(UUID blocker, UUID blocked) {
        jdbc.update("INSERT INTO user_block (blocker_id, blocked_id) VALUES (?, ?)", blocker, blocked);
        relate(blocker, "BLOCKED", "User", blocked);
    }

    /** Un plan que empieza a esa distancia de ahora ("-1 day", "2 hours") y dura una hora. */
    public UUID event(UUID owner, String visibility, String startsIn, UUID... participants) {
        UUID id = jdbc.queryForObject("""
                INSERT INTO event (owner_id, title, category_id, starts_at, ends_at, visibility)
                VALUES (?, 'Cena', (SELECT min(id) FROM category), now() + ?::interval,
                        now() + ?::interval + interval '1 hour', ?) RETURNING id
                """, UUID.class, owner, startsIn, startsIn, visibility);
        events.add(id);
        Timestamp startsAt = jdbc.queryForObject("SELECT starts_at FROM event WHERE id = ?", Timestamp.class, id);
        graph("CREATE (:Event {id: $id, startsAt: datetime($startsAt)})",
                Map.of("id", id.toString(), "startsAt", startsAt.toInstant().toString()));
        participant(id, owner, "owner", "accepted");
        relate(owner, "CREATED", "Event", id);
        for (UUID participant : participants) {
            join(id, participant);
        }
        return id;
    }

    public void join(UUID event, UUID user) {
        participant(event, user, "member", "accepted");
        relate(user, "JOINED", "Event", event);
    }

    public void participant(UUID event, UUID user, String role, String status) {
        jdbc.update("INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, ?, ?)", event, user,
                role, status);
    }

    public void at(UUID event, double lat, double lon) {
        jdbc.update("UPDATE event SET lat = ?, lon = ? WHERE id = ?", lat, lon, event);
    }

    public void category(UUID event, String slug) {
        jdbc.update("UPDATE event SET category_id = (SELECT id FROM category WHERE slug = ?) WHERE id = ?", slug,
                event);
    }

    /** Una publicación con una foto, de un plan pasado de su autor. */
    public UUID post(UUID author, String ago) {
        UUID eventId = event(author, "private", "-40 days");
        UUID albumId = jdbc.queryForObject("INSERT INTO album (event_id) VALUES (?) RETURNING id", UUID.class, eventId);
        UUID photoId = jdbc.queryForObject("""
                INSERT INTO photo (id, album_id, uploader_id, storage_key, content_type, size_bytes, width, height,
                                   blur_hash, status, uploaded_at)
                VALUES (gen_random_uuid(), ?, ?, 'test/' || gen_random_uuid() || '.jpg', 'image/jpeg', 100, 10, 10,
                        'LEHV6nWB2yk8pyo0adR*.7kCMdnj', 'ready', now())
                RETURNING id
                """, UUID.class, albumId, author);
        // En una sola sentencia: la portada (fk_post_cover) se comprueba al cerrar la transacción
        return jdbc.queryForObject("""
                WITH p AS (
                  INSERT INTO post (author_id, event_id, title, place_name, lat, lon, cover_photo_id, created_at)
                  VALUES (?, ?, 'Cena', 'Madrid', 40.416775, -3.70379, ?, now() - ?::interval)
                  RETURNING id, cover_photo_id)
                INSERT INTO post_photo (post_id, photo_id, position)
                SELECT id, cover_photo_id, 0 FROM p
                RETURNING post_id
                """, UUID.class, author, eventId, photoId, ago);
    }

    public void like(UUID post, UUID... by) {
        for (UUID user : by) {
            jdbc.update("INSERT INTO post_like (post_id, user_id) VALUES (?, ?)", post, user);
        }
    }

    public void comment(UUID post, UUID by) {
        jdbc.update("INSERT INTO post_comment (post_id, author_id, body) VALUES (?, ?, 'Hola')", post, by);
    }

    public void cancel(UUID event) {
        jdbc.update("UPDATE event SET status = 'cancelled' WHERE id = ?", event);
    }

    private void relate(UUID from, String type, String toLabel, UUID to) {
        graph("MATCH (a:User {id: $a}), (b:" + toLabel + " {id: $b}) CREATE (a)-[:" + type + "]->(b)",
                Map.of("a", from.toString(), "b", to.toString()));
    }

    private void graph(String cypher, Map<String, Object> params) {
        neo4j.query(cypher).bindAll(params).run();
    }
}
