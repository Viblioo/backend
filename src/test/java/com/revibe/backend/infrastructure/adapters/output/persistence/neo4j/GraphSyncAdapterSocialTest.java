package com.revibe.backend.infrastructure.adapters.output.persistence.neo4j;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.neo4j.core.Neo4jClient;

/** Eventos sociales: como con los participantes, manda el estado actual en PostgreSQL, no el tipo de evento. */
class GraphSyncAdapterSocialTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    private Neo4jClient neo4j;
    private FollowRepositoryPort follows;
    private FriendshipRepositoryPort friendships;
    private UserBlockRepositoryPort blocks;
    private GraphSyncAdapter adapter;

    @BeforeEach
    void setUp() {
        neo4j = mock(Neo4jClient.class, RETURNS_DEEP_STUBS);
        follows = mock(FollowRepositoryPort.class);
        friendships = mock(FriendshipRepositoryPort.class);
        blocks = mock(UserBlockRepositoryPort.class);
        adapter = new GraphSyncAdapter(neo4j, mock(EventParticipantRepositoryPort.class), follows, friendships,
                blocks);
    }

    @ParameterizedTest
    @EnumSource(value = OutboxEventType.class, names = {"FOLLOW_ADDED", "FOLLOW_REMOVED"})
    void existingFollowGetsTheRelationWhateverTheEventType(OutboxEventType type) {
        when(follows.exists(a, b)).thenReturn(true);

        assertThat(adapter.apply(event(type, "{\"followerId\":\"%s\",\"followedId\":\"%s\"}"))).isTrue();

        assertThat(cyphers()).singleElement().asString().contains("MERGE (a)-[:FOLLOWS]->(b)");
    }

    @ParameterizedTest
    @EnumSource(value = OutboxEventType.class, names = {"FOLLOW_ADDED", "FOLLOW_REMOVED"})
    void missingFollowLosesTheRelation(OutboxEventType type) {
        when(follows.exists(a, b)).thenReturn(false);

        assertThat(adapter.apply(event(type, "{\"followerId\":\"%s\",\"followedId\":\"%s\"}"))).isTrue();

        assertThat(cyphers()).singleElement().asString().contains("[r:FOLLOWS]").contains("DELETE r");
    }

    @Test
    void friendshipFollowsTheFriendshipRow() {
        when(friendships.exists(a, b)).thenReturn(true);

        adapter.apply(event(OutboxEventType.FRIEND_REMOVED, "{\"userA\":\"%s\",\"userB\":\"%s\"}"));

        assertThat(cyphers()).singleElement().asString().contains("MERGE (a)-[:FRIENDS_WITH]->(b)");
    }

    @Test
    void removedFriendshipIsDeletedInBothDirections() {
        when(friendships.exists(a, b)).thenReturn(false);

        adapter.apply(event(OutboxEventType.FRIEND_REMOVED, "{\"userA\":\"%s\",\"userB\":\"%s\"}"));

        // Sin flecha: borra la relación aunque se crease en el otro sentido
        assertThat(cyphers()).singleElement().asString().contains("-[r:FRIENDS_WITH]-(");
    }

    @Test
    void blockFollowsTheBlockRow() {
        when(blocks.exists(a, b)).thenReturn(true, true);

        adapter.apply(event(OutboxEventType.USER_UNBLOCKED, "{\"blockerId\":\"%s\",\"blockedId\":\"%s\"}"));

        assertThat(cyphers()).singleElement().asString().contains("MERGE (a)-[:BLOCKED]->(b)");
    }

    @Test
    void stateChangedWhileApplyingIsReapplied() {
        // Lee que sigue, escribe FOLLOWS, al releer ya no: borra y la relectura lo confirma
        when(follows.exists(a, b)).thenReturn(true, false, false);

        adapter.apply(event(OutboxEventType.FOLLOW_ADDED, "{\"followerId\":\"%s\",\"followedId\":\"%s\"}"));

        assertThat(cyphers()).satisfiesExactly(
                first -> assertThat(first).contains("MERGE (a)-[:FOLLOWS]->(b)"),
                second -> assertThat(second).contains("DELETE r"));
    }

    @Test
    void brokenPayloadIsAPermanentError() {
        var broken = new OutboxEvent(1L, OutboxEventType.USER_BLOCKED, "{\"blockerId\":\"" + a + "\"}", NOW, null, 0,
                null);

        assertThatThrownBy(() -> adapter.apply(broken)).isInstanceOf(IllegalArgumentException.class);
    }

    /** El payload con a y b en los dos %s. */
    private OutboxEvent event(OutboxEventType type, String payloadTemplate) {
        return new OutboxEvent(1L, type, payloadTemplate.formatted(a, b), NOW, null, 0, null);
    }

    private List<String> cyphers() {
        var captor = ArgumentCaptor.forClass(String.class);
        verify(neo4j, atLeastOnce()).query(captor.capture());
        return captor.getAllValues();
    }
}
