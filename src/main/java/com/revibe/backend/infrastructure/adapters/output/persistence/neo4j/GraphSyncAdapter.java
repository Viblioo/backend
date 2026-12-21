package com.revibe.backend.infrastructure.adapters.output.persistence.neo4j;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphSyncPort;
import com.revibe.backend.application.ports.output.outbox.GraphUnavailableException;
import com.revibe.backend.application.ports.output.social.FollowRepositoryPort;
import com.revibe.backend.application.ports.output.social.FriendshipRepositoryPort;
import com.revibe.backend.application.ports.output.social.UserBlockRepositoryPort;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.neo4j.driver.exceptions.ServiceUnavailableException;
import org.neo4j.driver.exceptions.SessionExpiredException;
import org.neo4j.driver.exceptions.TransientException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escribe en Neo4j: aplica los eventos de graph_outbox y la reconciliación de usuarios.
 * <p>
 * Todo tiene que ser idempotente (MERGE, no CREATE): si se aplica en Neo4j pero falla al marcarlo como procesado en
 * PostgreSQL, el evento se volverá a aplicar.
 * <p>
 * Los fallos de conexión/transitorios de Neo4j se traducen a {@link GraphUnavailableException} para que el outbox no
 * gaste intentos mientras Neo4j está caído.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GraphSyncAdapter implements GraphSyncPort {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Veces que se reescribe una relación si su estado en PostgreSQL cambia mientras se aplica. */
    static final int MAX_SYNC_ATTEMPTS = 3;

    /**
     * Crea/actualiza el nodo del evento, lo une a su creador y a su categoría. Todo con MERGE/SET: aplicarlo dos veces
     * deja el grafo igual. El FOREACH es el truco de Cypher para un "if": solo crea la categoría si no es null.
     */
    private static final String EVENT_CREATED_CYPHER = """
            MERGE (e:Event {id: $id})
            SET e.visibility = $visibility,
                e.startsAt   = datetime($startsAt),
                e.location   = CASE WHEN $lat IS NULL OR $lon IS NULL THEN null
                                    ELSE point({latitude: $lat, longitude: $lon}) END
            MERGE (u:User {id: $ownerId})
            MERGE (u)-[:CREATED]->(e)
            FOREACH (_ IN CASE WHEN $categoryId IS NULL THEN [] ELSE [1] END |
                MERGE (c:Category {id: $categoryId})
                MERGE (e)-[:IN_CATEGORY]->(c))
            """;

    /**
     * Igual que EVENT_CREATED pero si la categoría ha cambiado hay que quitar la relación con la antigua. También
     * idempotente: borrar y volver a crear IN_CATEGORY deja el grafo igual.
     */
    private static final String EVENT_UPDATED_CYPHER = """
            MERGE (e:Event {id: $id})
            SET e.visibility = $visibility,
                e.startsAt   = datetime($startsAt),
                e.location   = CASE WHEN $lat IS NULL OR $lon IS NULL THEN null
                                    ELSE point({latitude: $lat, longitude: $lon}) END
            MERGE (u:User {id: $ownerId})
            MERGE (u)-[:CREATED]->(e)
            WITH e
            OPTIONAL MATCH (e)-[old:IN_CATEGORY]->()
            DELETE old
            WITH DISTINCT e
            FOREACH (_ IN CASE WHEN $categoryId IS NULL THEN [] ELSE [1] END |
                MERGE (c:Category {id: $categoryId})
                MERGE (e)-[:IN_CATEGORY]->(c))
            """;

    /** El usuario está en el evento. MERGE: aplicarlo dos veces deja una sola relación. */
    private static final String PARTICIPANT_JOINED_CYPHER = """
            MERGE (u:User {id: $userId})
            MERGE (e:Event {id: $eventId})
            MERGE (u)-[:JOINED]->(e)
            """;

    /** El usuario no está en el evento. Si la relación ya no existe no hace nada: idempotente. */
    private static final String PARTICIPANT_NOT_JOINED_CYPHER = """
            MATCH (u:User {id: $userId})-[r:JOINED]->(e:Event {id: $eventId})
            DELETE r
            """;

    /** a sigue a b. MERGE de los nodos por si el USER_REGISTERED aún no se ha aplicado. */
    private static final String FOLLOWS_CYPHER = """
            MERGE (a:User {id: $from})
            MERGE (b:User {id: $to})
            MERGE (a)-[:FOLLOWS]->(b)
            """;

    private static final String NOT_FOLLOWS_CYPHER = """
            MATCH (:User {id: $from})-[r:FOLLOWS]->(:User {id: $to})
            DELETE r
            """;

    /**
     * Amistad: relación sin sentido en el dominio, pero Neo4j necesita uno al crearla. Siempre de userA (el menor) a
     * userB, así el MERGE no duplica. Para consultarla, sin flecha: (a)-[:FRIENDS_WITH]-(b).
     */
    private static final String FRIENDS_CYPHER = """
            MERGE (a:User {id: $from})
            MERGE (b:User {id: $to})
            MERGE (a)-[:FRIENDS_WITH]->(b)
            """;

    /** Sin flecha: borra la relación la crease quien la crease. */
    private static final String NOT_FRIENDS_CYPHER = """
            MATCH (:User {id: $from})-[r:FRIENDS_WITH]-(:User {id: $to})
            DELETE r
            """;

    private static final String BLOCKED_CYPHER = """
            MERGE (a:User {id: $from})
            MERGE (b:User {id: $to})
            MERGE (a)-[:BLOCKED]->(b)
            """;

    private static final String NOT_BLOCKED_CYPHER = """
            MATCH (:User {id: $from})-[r:BLOCKED]->(:User {id: $to})
            DELETE r
            """;

    /**
     * Neo4jClient y no UserNeoRepository: los repositorios de Spring Data son @Transactional y, al llamarlos desde
     * ProcessGraphOutboxService, se unirían a su transacción de PostgreSQL. Una excepción de Neo4j la marcaría como
     * rollback-only y se perdería el lote entero (incluido el markFailed). Neo4jClient ejecuta en auto-commit.
     */
    private final Neo4jClient neo4j;

    /** Para EVENT_JOINED / EVENT_LEFT: el estado real del participante en PostgreSQL, no el que dice el evento. */
    private final EventParticipantRepositoryPort participantRepository;

    /** Para los eventos sociales: igual que con los participantes, manda el estado actual de PostgreSQL. */
    private final FollowRepositoryPort followRepository;
    private final FriendshipRepositoryPort friendshipRepository;
    private final UserBlockRepositoryPort blockRepository;

    @Override
    public boolean apply(OutboxEvent event) {
        return switch (event.getEventType()) {
            case USER_REGISTERED -> applyUserRegistered(event);
            case EVENT_CREATED -> applyEvent(event, EVENT_CREATED_CYPHER);
            case EVENT_UPDATED -> applyEvent(event, EVENT_UPDATED_CYPHER);
            case EVENT_JOINED, EVENT_LEFT -> applyParticipant(event);
            case FOLLOW_ADDED, FOLLOW_REMOVED -> applyFollow(event);
            case FRIEND_ADDED, FRIEND_REMOVED -> applyFriendship(event);
            case USER_BLOCKED, USER_UNBLOCKED -> applyBlock(event);
            case USER_DELETED -> applyUserDeleted(event);
        };
    }

    @Override
    public int ensureUsers(List<UUID> userIds) {
        if (userIds.isEmpty()) {
            return 0;
        }
        List<String> ids = userIds.stream().map(UUID::toString).toList();
        var summary = neo4j(() -> neo4j.query("UNWIND $ids AS id MERGE (:User {id: id})")
                .bind(ids)
                .to("ids")
                .run());
        return summary.counters().nodesCreated();
    }

    @Override
    public int ensureEvents(List<UUID> eventIds) {
        if (eventIds.isEmpty()) {
            return 0;
        }
        List<String> ids = eventIds.stream().map(UUID::toString).toList();
        var summary = neo4j(() -> neo4j.query("UNWIND $ids AS id MERGE (:Event {id: id})")
                .bind(ids)
                .to("ids")
                .run());
        return summary.counters().nodesCreated();
    }

    private boolean applyUserRegistered(OutboxEvent event) {
        // Payload roto = error permanente: sale como excepción normal y gasta un intento
        var payload = JSON.readValue(event.getPayload(), UserPayload.class);
        if (payload.userId() == null) {
            throw new IllegalArgumentException("Payload sin userId en el evento " + event.getId());
        }
        neo4j(() -> neo4j.query("MERGE (:User {id: $id})").bind(payload.userId().toString()).to("id").run());
        return true;
    }

    /** Cuenta borrada: fuera su nodo y todas sus relaciones. DETACH DELETE de algo que no existe no hace nada. */
    private boolean applyUserDeleted(OutboxEvent event) {
        var payload = JSON.readValue(event.getPayload(), UserPayload.class);
        if (payload.userId() == null) {
            throw new IllegalArgumentException("Payload sin userId en el evento " + event.getId());
        }
        neo4j(() -> neo4j.query("MATCH (u:User {id: $id}) DETACH DELETE u")
                .bind(payload.userId().toString())
                .to("id")
                .run());
        return true;
    }

    private boolean applyEvent(OutboxEvent event, String cypher) {
        // Payload roto = error permanente: sale como excepción normal y gasta un intento
        var payload = JSON.readValue(event.getPayload(), EventPayload.class);
        if (payload.eventId() == null || payload.ownerId() == null || payload.startsAt() == null
                || payload.visibility() == null) {
            throw new IllegalArgumentException("Payload incompleto en el evento " + event.getId());
        }

        // HashMap y no Map.of: Map.of no admite null y lat/lon/categoryId pueden serlo
        var params = new HashMap<String, Object>();
        params.put("id", payload.eventId().toString());
        params.put("ownerId", payload.ownerId().toString());
        params.put("visibility", payload.visibility().toUpperCase(Locale.ROOT)); // "public" → "PUBLIC" (enum de EventNode)
        params.put("startsAt", payload.startsAt().toString()); // ISO-8601 → datetime() en Cypher
        params.put("lat", toDouble(payload.lat())); // el driver no acepta BigDecimal
        params.put("lon", toDouble(payload.lon()));
        params.put("categoryId", payload.categoryId() == null ? null : payload.categoryId().longValue());

        neo4j(() -> neo4j.query(cypher).bindAll(params).run());
        return true;
    }

    /**
     * EVENT_JOINED y EVENT_LEFT se tratan igual: el grafo se pone como está ahora el participante en PostgreSQL, sin
     * mirar el tipo. Con varios workers (FOR UPDATE SKIP LOCKED) un JOINED antiguo puede aplicarse después de un LEFT
     * más nuevo, así que el tipo no sirve para decidir.
     * <p>
     * Sin bloqueos (no se retiene una fila de PostgreSQL mientras se llama a Neo4j): se lee el estado, se escribe en
     * Neo4j y se vuelve a leer. Si ha cambiado entre medias se reaplica con el nuevo. Quien escribe el último siempre
     * relee después de escribir, así que Neo4j acaba igual que PostgreSQL, también si la fila no existía y aparece por
     * un join concurrente. Las lecturas son de solo la columna status (no pasan por la caché de JPA) y, en READ
     * COMMITTED, cada una ve lo último confirmado.
     */
    private boolean applyParticipant(OutboxEvent event) {
        // Payload roto = error permanente: sale como excepción normal y gasta un intento
        var payload = JSON.readValue(event.getPayload(), ParticipantPayload.class);
        if (payload.eventId() == null || payload.userId() == null) {
            throw new IllegalArgumentException("Payload incompleto en el evento " + event.getId());
        }
        UUID eventId = payload.eventId();
        UUID userId = payload.userId();

        return syncWithPostgres(() -> isJoined(eventId, userId),
                joined -> writeParticipation(eventId, userId, joined),
                "El participante %s del evento %s".formatted(userId, eventId));
    }

    /**
     * FOLLOW_ADDED y FOLLOW_REMOVED se tratan igual (como JOINED/LEFT): el grafo se pone como está el follow ahora en
     * PostgreSQL. Las solicitudes pendientes no tienen fila en follow, así que nunca llegan al grafo.
     */
    private boolean applyFollow(OutboxEvent event) {
        var payload = JSON.readValue(event.getPayload(), FollowPayload.class);
        if (payload.followerId() == null || payload.followedId() == null) {
            throw new IllegalArgumentException("Payload incompleto en el evento " + event.getId());
        }
        UUID from = payload.followerId();
        UUID to = payload.followedId();
        return syncWithPostgres(() -> followRepository.exists(from, to),
                follows -> writeRelation(follows ? FOLLOWS_CYPHER : NOT_FOLLOWS_CYPHER, from, to),
                "El follow %s -> %s".formatted(from, to));
    }

    /** FRIEND_ADDED y FRIEND_REMOVED: el grafo se pone como está ahora la fila de friendship. */
    private boolean applyFriendship(OutboxEvent event) {
        var payload = JSON.readValue(event.getPayload(), FriendshipPayload.class);
        if (payload.userA() == null || payload.userB() == null) {
            throw new IllegalArgumentException("Payload incompleto en el evento " + event.getId());
        }
        UUID a = payload.userA();
        UUID b = payload.userB();
        return syncWithPostgres(() -> friendshipRepository.exists(a, b),
                friends -> writeRelation(friends ? FRIENDS_CYPHER : NOT_FRIENDS_CYPHER, a, b),
                "La amistad %s - %s".formatted(a, b));
    }

    /** USER_BLOCKED y USER_UNBLOCKED: el grafo se pone como está ahora la fila de user_block. */
    private boolean applyBlock(OutboxEvent event) {
        var payload = JSON.readValue(event.getPayload(), BlockPayload.class);
        if (payload.blockerId() == null || payload.blockedId() == null) {
            throw new IllegalArgumentException("Payload incompleto en el evento " + event.getId());
        }
        UUID from = payload.blockerId();
        UUID to = payload.blockedId();
        return syncWithPostgres(() -> blockRepository.exists(from, to),
                blocked -> writeRelation(blocked ? BLOCKED_CYPHER : NOT_BLOCKED_CYPHER, from, to),
                "El bloqueo %s -> %s".formatted(from, to));
    }

    /**
     * Lee el estado en PostgreSQL, lo escribe en Neo4j y lo relee; si ha cambiado entre medias, reaplica. Quien escribe
     * el último siempre relee después de escribir, así que Neo4j acaba igual que PostgreSQL aunque los eventos se
     * apliquen desordenados.
     */
    private boolean syncWithPostgres(BooleanSupplier stateInPostgres, Consumer<Boolean> writeToGraph, String what) {
        boolean state = stateInPostgres.getAsBoolean();
        for (int attempt = 1; attempt <= MAX_SYNC_ATTEMPTS; attempt++) {
            writeToGraph.accept(state);
            boolean now = stateInPostgres.getAsBoolean();
            if (now == state) {
                return true;
            }
            state = now;
        }
        // Sigue cambiando: excepción normal, el outbox gasta un intento y lo reintenta en la siguiente pasada sin
        // cortar el resto del lote (GraphUnavailableException lo cortaría, y Neo4j sí está disponible)
        throw new IllegalStateException(what + " cambia de estado sin parar; se reintentará");
    }

    private void writeRelation(String cypher, UUID from, UUID to) {
        neo4j(() -> neo4j.query(cypher)
                .bind(from.toString())
                .to("from")
                .bind(to.toString())
                .to("to")
                .run());
    }

    private boolean isJoined(UUID eventId, UUID userId) {
        return participantRepository.findStatus(eventId, userId)
                .map(status -> status == ParticipantStatus.ACCEPTED)
                .orElse(false);
    }

    private void writeParticipation(UUID eventId, UUID userId, boolean joined) {
        String cypher = joined ? PARTICIPANT_JOINED_CYPHER : PARTICIPANT_NOT_JOINED_CYPHER;
        neo4j(() -> neo4j.query(cypher)
                .bind(eventId.toString())
                .to("eventId")
                .bind(userId.toString())
                .to("userId")
                .run());
    }

    private static Double toDouble(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }

    /** Ejecuta una operación en Neo4j traduciendo los fallos de disponibilidad. */
    private <T> T neo4j(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (RuntimeException e) {
            if (isUnavailable(e)) {
                throw new GraphUnavailableException("Neo4j no disponible: " + e.getMessage(), e);
            }
            throw e;
        }
    }

    /**
     * Neo4jClient a veces devuelve la excepción del driver y a veces la traduce a una DataAccessException de Spring: se
     * revisa toda la cadena de causas.
     */
    private static boolean isUnavailable(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ServiceUnavailableException
                    || t instanceof SessionExpiredException
                    || t instanceof TransientException
                    || t instanceof TransientDataAccessException
                    || t instanceof RecoverableDataAccessException
                    || t instanceof DataAccessResourceFailureException) {
                return true;
            }
        }
        return false;
    }

    /** {"userId": "..."}: lo escribe ActivateAccountService. */
    private record UserPayload(UUID userId) {
    }

    /** {"eventId": "...", "ownerId": "...", ...}: lo escriben CreateEventService y UpdateEventService. */
    private record EventPayload(
            UUID eventId,
            UUID ownerId,
            Short categoryId,
            String visibility,
            Instant startsAt,
            BigDecimal lat,
            BigDecimal lon) {
    }

    /** {"eventId": "...", "userId": "..."}: lo escriben JoinEventService y LeaveEventService. */
    private record ParticipantPayload(UUID eventId, UUID userId) {
    }

    /** {"followerId": "...", "followedId": "..."}: lo escribe SocialOutbox. */
    private record FollowPayload(UUID followerId, UUID followedId) {
    }

    /** {"userA": "...", "userB": "..."} ordenados como en friendship: lo escribe SocialOutbox. */
    private record FriendshipPayload(UUID userA, UUID userB) {
    }

    /** {"blockerId": "...", "blockedId": "..."}: lo escribe SocialOutbox. */
    private record BlockPayload(UUID blockerId, UUID blockedId) {
    }
}
