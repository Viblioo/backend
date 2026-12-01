package com.revibe.backend.infrastructure.adapters.output.persistence.neo4j;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.OutboxEventType;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.neo4j.core.Neo4jClient;

/**
 * EVENT_JOINED y EVENT_LEFT: el Cypher depende del estado actual en PostgreSQL, no del tipo de evento, y se relee
 * después de escribir por si ha cambiado entre medias.
 */
class GraphSyncAdapterParticipantTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final String JOINED = "MERGE (u)-[:JOINED]->(e)";
    private static final String NOT_JOINED = "DELETE r";

    private final UUID eventId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    private Neo4jClient neo4j;
    private EventParticipantRepositoryPort participantRepository;
    private GraphSyncAdapter adapter;

    @BeforeEach
    void setUp() {
        neo4j = mock(Neo4jClient.class, RETURNS_DEEP_STUBS);
        participantRepository = mock(EventParticipantRepositoryPort.class);
        adapter = new GraphSyncAdapter(neo4j, participantRepository, mock(FollowRepositoryPort.class),
                mock(FriendshipRepositoryPort.class), mock(UserBlockRepositoryPort.class));
    }

    @ParameterizedTest
    @EnumSource(value = OutboxEventType.class, names = {"EVENT_JOINED", "EVENT_LEFT"})
    void stableAcceptedParticipantGetsTheRelationWhateverTheEventType(OutboxEventType type) {
        givenStatuses(Optional.of(ParticipantStatus.ACCEPTED));

        assertThat(adapter.apply(event(type))).isTrue();

        assertThat(cyphers()).singleElement().asString().contains(JOINED);
        verify(participantRepository, times(2)).findStatus(eventId, userId); // lectura + relectura
    }

    @ParameterizedTest
    @EnumSource(value = OutboxEventType.class, names = {"EVENT_JOINED", "EVENT_LEFT"})
    void stableParticipantWhoLeftLosesTheRelationWhateverTheEventType(OutboxEventType type) {
        givenStatuses(Optional.of(ParticipantStatus.LEFT));

        assertThat(adapter.apply(event(type))).isTrue();

        assertThat(cyphers()).singleElement().asString().contains(NOT_JOINED);
    }

    @Test
    void stateChangedBetweenReadAndRereadIsReapplied() {
        // Lee ACCEPTED, escribe JOINED, al releer ya es LEFT: reaplica con LEFT y la relectura lo confirma
        givenStatuses(Optional.of(ParticipantStatus.ACCEPTED), Optional.of(ParticipantStatus.LEFT),
                Optional.of(ParticipantStatus.LEFT));

        assertThat(adapter.apply(event(OutboxEventType.EVENT_JOINED))).isTrue();

        assertThat(cyphers()).satisfiesExactly(
                first -> assertThat(first).contains(JOINED),
                second -> assertThat(second).contains(NOT_JOINED));
    }

    @Test
    void missingRowThatBecomesAcceptedEndsJoined() {
        // No había fila (DELETE) y un join concurrente la crea: la relectura la ve y hace el MERGE
        givenStatuses(Optional.empty(), Optional.of(ParticipantStatus.ACCEPTED),
                Optional.of(ParticipantStatus.ACCEPTED));

        assertThat(adapter.apply(event(OutboxEventType.EVENT_LEFT))).isTrue();

        assertThat(cyphers()).satisfiesExactly(
                first -> assertThat(first).contains(NOT_JOINED),
                second -> assertThat(second).contains(JOINED));
    }

    @Test
    void stateThatKeepsChangingFailsAfterMaxAttempts() {
        // Cambia en cada relectura: tras 3 escrituras se rinde y el outbox lo reintentará
        givenStatuses(Optional.of(ParticipantStatus.ACCEPTED), Optional.of(ParticipantStatus.LEFT),
                Optional.of(ParticipantStatus.ACCEPTED), Optional.of(ParticipantStatus.LEFT));

        assertThatThrownBy(() -> adapter.apply(event(OutboxEventType.EVENT_JOINED)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(cyphers()).hasSize(GraphSyncAdapter.MAX_SYNC_ATTEMPTS);
    }

    @Test
    void brokenPayloadIsAPermanentError() {
        var broken = new OutboxEvent(1L, OutboxEventType.EVENT_LEFT, "{\"eventId\":\"" + eventId + "\"}", NOW, null,
                0, null);

        assertThatThrownBy(() -> adapter.apply(broken)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(participantRepository);
    }

    @SafeVarargs
    private void givenStatuses(Optional<ParticipantStatus> first, Optional<ParticipantStatus>... rest) {
        when(participantRepository.findStatus(eventId, userId)).thenReturn(first, rest);
    }

    private OutboxEvent event(OutboxEventType type) {
        String payload = "{\"eventId\":\"%s\",\"userId\":\"%s\"}".formatted(eventId, userId);
        return new OutboxEvent(1L, type, payload, NOW, null, 0, null);
    }

    /** Los Cypher ejecutados, en orden. */
    private List<String> cyphers() {
        var captor = ArgumentCaptor.forClass(String.class);
        verify(neo4j, atLeastOnce()).query(captor.capture());
        return captor.getAllValues();
    }
}
