package com.revibe.backend.infrastructure.adapters.output.persistence.neo4j;

import com.revibe.backend.application.ports.output.event.EventParticipantRepositoryPort;
import com.revibe.backend.application.ports.output.outbox.GraphSyncPort;
import com.revibe.backend.application.ports.output.outbox.GraphUnavailableException;
import com.revibe.backend.domain.model.OutboxEvent;
import com.revibe.backend.domain.model.ParticipantStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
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

    /** Veces que se escribe un JOINED/LEFT si el participante cambia de estado mientras tanto. */
    static final int MAX_PARTICIPANT_SYNC_ATTEMPTS = 3;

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

    /**
     * Neo4jClient y no UserNeoRepository: los repositorios de Spring Data son @Transactional y, al llamarlos desde
     * ProcessGraphOutboxService, se unirían a su transacción de PostgreSQL. Una excepción de Neo4j la marcaría como
     * rollback-only y se perdería el lote entero (incluido el markFailed). Neo4jClient ejecuta en auto-commit.
     */
    private final Neo4jClient neo4j;

    /** Para EVENT_JOINED / EVENT_LEFT: el estado real del participante en PostgreSQL, no el que dice el evento. */
    private final EventParticipantRepositoryPort participantRepository;

    @Override
    public boolean apply(OutboxEvent event) {
        return switch (event.getEventType()) {
            case USER_REGISTERED -> applyUserRegistered(event);
            case EVENT_CREATED -> applyEvent(event, EVENT_CREATED_CYPHER);
            case EVENT_UPDATED -> applyEvent(event, EVENT_UPDATED_CYPHER);
            case EVENT_JOINED, EVENT_LEFT -> applyParticipant(event);
            case FRIEND_ADDED -> {
                log.warn("Evento de grafo {} ({}) aún sin implementar: se queda pendiente", event.getId(),
                        event.getEventType());
                yield false;
            }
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

        boolean joined = isJoined(eventId, userId);
        for (int attempt = 1; attempt <= MAX_PARTICIPANT_SYNC_ATTEMPTS; attempt++) {
            writeParticipation(eventId, userId, joined);
            boolean now = isJoined(eventId, userId);
            if (now == joined) {
                return true;
            }
            joined = now;
        }
        // Sigue cambiando: excepción normal, el outbox gasta un intento y lo reintenta en la siguiente pasada sin
        // cortar el resto del lote (GraphUnavailableException lo cortaría, y Neo4j sí está disponible)
        throw new IllegalStateException("El participante %s del evento %s cambia de estado sin parar; se reintentará"
                .formatted(userId, eventId));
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
}
