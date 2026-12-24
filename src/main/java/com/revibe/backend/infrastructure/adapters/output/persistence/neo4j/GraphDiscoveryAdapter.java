package com.revibe.backend.infrastructure.adapters.output.persistence.neo4j;

import com.revibe.backend.application.ports.output.discovery.GraphDiscoveryPort;
import com.revibe.backend.application.ports.output.discovery.UserCandidate;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.neo4j.driver.Value;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GraphDiscoveryAdapter implements GraphDiscoveryPort {

    /** Tres caminos hasta otra persona (seguidos en común, planes en común y quien te sigue), juntos por persona. */
    private static final String USER_CANDIDATES_CYPHER = """
            MATCH (me:User {id: $me})
            CALL {
                WITH me
                MATCH (me)-[:FOLLOWS]->(friend:User)-[:FOLLOWS]->(other:User)
                RETURN other, friend.id AS friendId, null AS eventId, 0 AS follows
              UNION ALL
                WITH me
                MATCH (me)-[:CREATED|JOINED]->(e:Event)<-[:CREATED|JOINED]-(other:User)
                WHERE e.startsAt <= datetime($now)
                RETURN other, null AS friendId, e.id AS eventId, 0 AS follows
              UNION ALL
                WITH me
                MATCH (me)<-[:FOLLOWS]-(other:User)
                RETURN other, null AS friendId, null AS eventId, 1 AS follows
            }
            WITH me, other, collect(DISTINCT friendId) AS friends, collect(DISTINCT eventId) AS plans,
                 max(follows) = 1 AS followsMe
            WHERE other <> me AND NOT (me)-[:FOLLOWS]->(other) AND NOT (me)-[:BLOCKED]-(other)
            RETURN other.id AS id, friends, plans, followsMe
            ORDER BY CASE WHEN followsMe THEN 5 ELSE 0 END + size(friends) + size(plans) DESC, id
            LIMIT $limit
            """;

    private final Neo4jClient neo4j;

    @Override
    public List<UserCandidate> findUserCandidates(UUID viewerId, Instant now, int limit) {
        return Neo4jAvailability.call(() -> List.copyOf(neo4j.query(USER_CANDIDATES_CYPHER)
                .bind(viewerId.toString())
                .to("me")
                .bind(now.toString())
                .to("now")
                .bind(limit)
                .to("limit")
                .fetchAs(UserCandidate.class)
                .mappedBy((types, row) -> new UserCandidate(uuid(row.get("id")), row.get("followsMe").asBoolean(),
                        row.get("friends").asList(GraphDiscoveryAdapter::uuid),
                        row.get("plans").asList(GraphDiscoveryAdapter::uuid)))
                .all()));
    }

    private static UUID uuid(Value value) {
        return UUID.fromString(value.asString());
    }
}
